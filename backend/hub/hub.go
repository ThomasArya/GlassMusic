package hub

import (
	"errors"
	"sync"
	"time"

	"github.com/gorilla/websocket"
)

const (
	// writeQueueSize bounds the frames waiting for one socket. A client that
	// falls this far behind is closed rather than allowed to slow the party
	// down or grow memory without bound.
	writeQueueSize = 64
	writeDeadline  = 5 * time.Second
)

var (
	errConnClosed = errors.New("websocket connection closed")
	errSlowClient = errors.New("websocket write queue full")
)

// SafeConn serialises writes to a WebSocket through a bounded queue and one
// writer goroutine. Callers never block on a slow peer's socket: a frame is
// either queued or, when the client has fallen too far behind, the connection
// is closed so it can reconnect.
type SafeConn struct {
	conn *websocket.Conn
	send chan interface{}
	done chan struct{}

	mu     sync.Mutex
	closed bool
	once   sync.Once
}

func NewSafeConn(conn *websocket.Conn) *SafeConn {
	s := &SafeConn{
		conn: conn,
		send: make(chan interface{}, writeQueueSize),
		done: make(chan struct{}),
	}
	go s.writeLoop()
	return s
}

type closeRequest struct{}

func (s *SafeConn) writeLoop() {
	for {
		select {
		case <-s.done:
			return
		case v := <-s.send:
			// The done channel can close between the enqueue and this write;
			// checking first avoids writing after shutdown.
			select {
			case <-s.done:
				return
			default:
			}
			if _, ok := v.(closeRequest); ok {
				s.closeConn()
				return
			}
			_ = s.conn.SetWriteDeadline(time.Now().Add(writeDeadline))
			if err := s.conn.WriteJSON(v); err != nil {
				s.closeConn()
				return
			}
		}
	}
}

// WriteJSON queues v for delivery and returns immediately. A full queue means
// the peer is not reading; the socket is closed and the error returned.
func (s *SafeConn) WriteJSON(v interface{}) error {
	s.mu.Lock()
	if s.closed {
		s.mu.Unlock()
		return errConnClosed
	}
	select {
	case s.send <- v:
		s.mu.Unlock()
		return nil
	default:
		s.mu.Unlock()
		s.Close()
		return errSlowClient
	}
}

// CloseAfterFlush queues a close after the frames already queued, so a final
// "bye" is written before the socket closes. If the queue is full the socket
// is closed immediately instead.
func (s *SafeConn) CloseAfterFlush() {
	s.mu.Lock()
	if s.closed {
		s.mu.Unlock()
		return
	}
	s.closed = true
	select {
	case s.send <- closeRequest{}:
		s.mu.Unlock()
	default:
		s.mu.Unlock()
		s.closeConn()
	}
}

// Close is idempotent and safe to call from any goroutine, including while a
// write is blocked on the socket.
func (s *SafeConn) Close() error {
	s.closeConn()
	return nil
}

func (s *SafeConn) closeConn() {
	s.once.Do(func() {
		s.mu.Lock()
		s.closed = true
		close(s.done)
		s.mu.Unlock()
		_ = s.conn.Close()
	})
}

// Hub coordinates active WebSocket connections across rooms.
type Hub struct {
	mu      sync.RWMutex
	sockets map[string]map[string]*SafeConn // code -> memberId -> SafeConn
}

func NewHub() *Hub {
	return &Hub{
		sockets: make(map[string]map[string]*SafeConn),
	}
}

// Attach takes ownership of a freshly dialled connection and starts its
// writer goroutine.
func (h *Hub) Attach(code, memberId string, conn *websocket.Conn) *SafeConn {
	return h.AttachConn(code, memberId, NewSafeConn(conn))
}

// AttachConn registers an already-created SafeConn. It lets the caller queue a
// welcome frame before the socket becomes visible to broadcasts, so welcome is
// always the first frame the client receives.
func (h *Hub) AttachConn(code, memberId string, sc *SafeConn) *SafeConn {
	h.mu.Lock()
	room, ok := h.sockets[code]
	if !ok {
		room = make(map[string]*SafeConn)
		h.sockets[code] = room
	}
	prev := room[memberId]
	room[memberId] = sc
	h.mu.Unlock()

	// Close previous connection outside lock so it doesn't stall other parties
	if prev != nil && prev != sc {
		_ = prev.Close()
	}
	return sc
}

// Detach removes sc from the room only if it is still the registered socket
// for memberId, and reports whether it actually removed it. A replaced socket's
// disconnect must not mark the newer connection offline.
func (h *Hub) Detach(code, memberId string, sc *SafeConn) bool {
	h.mu.Lock()
	defer h.mu.Unlock()

	room, ok := h.sockets[code]
	if !ok {
		return false
	}
	removed := false
	if room[memberId] == sc {
		delete(room, memberId)
		removed = true
	}
	if len(room) == 0 {
		delete(h.sockets, code)
	}
	return removed
}

func (h *Hub) DropParty(code string) {
	h.mu.Lock()
	room := h.sockets[code]
	delete(h.sockets, code)
	h.mu.Unlock()

	if room != nil {
		for _, sc := range room {
			_ = sc.Close()
		}
	}
}

// ClosePartyAfterFlush removes a party's sockets from the hub and closes each
// one after queued frames (such as a final bye) are written. It is used when a
// party expires while someone is still connected.
func (h *Hub) ClosePartyAfterFlush(code string) {
	h.mu.Lock()
	room := h.sockets[code]
	delete(h.sockets, code)
	h.mu.Unlock()

	if room != nil {
		for _, sc := range room {
			sc.CloseAfterFlush()
		}
	}
}

// CloseAll closes every socket. Used on graceful shutdown.
func (h *Hub) CloseAll() {
	h.mu.Lock()
	rooms := h.sockets
	h.sockets = make(map[string]map[string]*SafeConn)
	h.mu.Unlock()

	for _, room := range rooms {
		for _, sc := range room {
			_ = sc.Close()
		}
	}
}

func (h *Hub) MembersOnline(code string) []string {
	h.mu.RLock()
	defer h.mu.RUnlock()

	room := h.sockets[code]
	if room == nil {
		return nil
	}
	members := make([]string, 0, len(room))
	for mid := range room {
		members = append(members, mid)
	}
	return members
}

func (h *Hub) ActiveCodes() []string {
	h.mu.RLock()
	defer h.mu.RUnlock()

	codes := make([]string, 0, len(h.sockets))
	for c := range h.sockets {
		codes = append(codes, c)
	}
	return codes
}

func (h *Hub) Send(code, memberId string, payload interface{}) {
	h.mu.RLock()
	room := h.sockets[code]
	var target *SafeConn
	if room != nil {
		target = room[memberId]
	}
	h.mu.RUnlock()

	if target != nil {
		_ = target.WriteJSON(payload)
	}
}

func (h *Hub) CloseMember(code, memberId string) {
	h.mu.RLock()
	room := h.sockets[code]
	var target *SafeConn
	if room != nil {
		target = room[memberId]
	}
	h.mu.RUnlock()
	if target != nil {
		target.CloseAfterFlush()
	}
}

// Broadcast queues payload to every member of the party except skipMemberId,
// returning immediately. Delivery per socket is FIFO; a stalled client's queue
// fills on its own writer goroutine and it is disconnected without holding up
// anyone else. No goroutines are spawned per broadcast.
func (h *Hub) Broadcast(code string, payload interface{}, skipMemberId string) {
	h.mu.RLock()
	room := h.sockets[code]
	if room == nil || len(room) == 0 {
		h.mu.RUnlock()
		return
	}
	targets := make([]*SafeConn, 0, len(room))
	for mid, sc := range room {
		if mid != skipMemberId {
			targets = append(targets, sc)
		}
	}
	h.mu.RUnlock()

	for _, sc := range targets {
		_ = sc.WriteJSON(payload)
	}
}
