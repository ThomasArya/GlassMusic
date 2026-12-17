package main

import (
	"bytes"
	"encoding/json"
	"fmt"
	"net/http"
	"net/url"
	"strings"
	"testing"
	"time"

	"github.com/gorilla/websocket"

	"github.com/KabirSinghBhatia/BitChord/backend/config"
	"github.com/KabirSinghBhatia/BitChord/backend/protocol"
)

func postJSONMap(t *testing.T, tsURL, path, token string, body interface{}) (*http.Response, map[string]interface{}) {
	t.Helper()
	b, _ := json.Marshal(body)
	req, _ := http.NewRequest(http.MethodPost, tsURL+path, bytes.NewReader(b))
	req.Header.Set("Content-Type", "application/json")
	if token != "" {
		req.Header.Set("Authorization", "Bearer "+token)
	}
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("POST %s: %v", path, err)
	}
	defer res.Body.Close()
	var out map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&out)
	return res, out
}

func dialWS(t *testing.T, tsURL, code, token string) *websocket.Conn {
	t.Helper()
	u, _ := url.Parse(tsURL)
	u.Scheme = "ws"
	u.Path = fmt.Sprintf("/ws/parties/%s", code)
	headers := http.Header{}
	headers.Set("Authorization", "Bearer "+token)
	ws, _, err := websocket.DefaultDialer.Dial(u.String(), headers)
	if err != nil {
		t.Fatalf("dial ws: %v", err)
	}
	return ws
}

func readUntilType(t *testing.T, ws *websocket.Conn, want string, timeout time.Duration) map[string]interface{} {
	t.Helper()
	deadline := time.Now().Add(timeout)
	for {
		_ = ws.SetReadDeadline(deadline)
		var f map[string]interface{}
		if err := ws.ReadJSON(&f); err != nil {
			t.Fatalf("waiting for frame %q: %v", want, err)
		}
		if f["type"] == want {
			return f
		}
	}
}

func TestConfigAndVersionEndpoints(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	res, err := http.Get(ts.URL + "/api/config")
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/config: status %v err %v", res.StatusCode, err)
	}
	var cfg map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&cfg)
	if cfg["version"] != protocol.ServerVersion {
		t.Errorf("config version = %v, want %s", cfg["version"], protocol.ServerVersion)
	}
	if cfg["maxMembers"] != float64(config.MaxMembers) {
		t.Errorf("config maxMembers = %v, want %d", cfg["maxMembers"], config.MaxMembers)
	}
	caps, _ := cfg["capabilities"].([]interface{})
	foundChat := false
	for _, c := range caps {
		if c == "chat" {
			foundChat = true
		}
	}
	if !foundChat {
		t.Errorf("config capabilities missing chat: %v", cfg["capabilities"])
	}

	resV, err := http.Get(ts.URL + "/api/version")
	if err != nil || resV.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/version failed")
	}
	var ver map[string]interface{}
	_ = json.NewDecoder(resV.Body).Decode(&ver)
	if ver["version"] != protocol.ServerVersion || ver["protocol"] != float64(protocol.ProtocolVersion) {
		t.Errorf("unexpected version payload: %v", ver)
	}
}

func TestCreatePartyUsesConfiguredMaxMembers(t *testing.T) {
	prev := config.MaxMembers
	config.MaxMembers = 7
	t.Cleanup(func() { config.MaxMembers = prev })

	ts := setupTestServer()
	defer ts.Close()

	res, out := postJSONMap(t, ts.URL, "/api/parties", "", map[string]string{
		"userId": "u_cfg", "deviceId": "d_cfg", "displayName": "Cfg",
	})
	if res.StatusCode != http.StatusCreated {
		t.Fatalf("create status = %d body=%v", res.StatusCode, out)
	}
	partyMap, _ := out["party"].(map[string]interface{})
	if partyMap["maxMembers"] != float64(7) {
		t.Fatalf("new party maxMembers = %v, want configured 7", partyMap["maxMembers"])
	}
}

func TestJoinAndPreviewRateLimited(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	joinLimiter = newIPRateLimiter(time.Minute, 1, 100)
	_, _ = http.Post(ts.URL+"/api/parties/ABC123/join", "application/json",
		strings.NewReader(`{"userId":"u","deviceId":"d","displayName":"N"}`))
	req, _ := http.NewRequest(http.MethodPost, ts.URL+"/api/parties/ABC123/join", strings.NewReader(`{"userId":"u","deviceId":"d","displayName":"N"}`))
	req.Header.Set("Content-Type", "application/json")
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("join request: %v", err)
	}
	res.Body.Close()
	if res.StatusCode != http.StatusTooManyRequests {
		t.Fatalf("second join from one IP: status %d, want 429", res.StatusCode)
	}

	previewLimiter = newIPRateLimiter(time.Minute, 1, 100)
	for i, want := range []int{http.StatusNotFound, http.StatusTooManyRequests} {
		res, err := http.Get(ts.URL + "/api/parties/ZZZ999/preview")
		if err != nil {
			t.Fatalf("preview %d: %v", i, err)
		}
		res.Body.Close()
		if res.StatusCode != want {
			t.Fatalf("preview %d: status %d, want %d", i, res.StatusCode, want)
		}
	}
}

// Reconnecting with the same token replaces the old socket, and the old
// socket's teardown must not mark the member offline.
func TestReconnectKeepsMemberOnline(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	_, created := postJSONMap(t, ts.URL, "/api/parties", "", map[string]string{
		"userId": "u_rec", "deviceId": "d_rec", "displayName": "Rec",
	})
	code := created["code"].(string)
	token := created["token"].(string)

	first := dialWS(t, ts.URL, code, token)
	readUntilType(t, first, protocol.FrameWelcome, 2*time.Second)
	_ = first.SetReadDeadline(time.Time{})
	firstClosed := make(chan struct{})
	go func() {
		defer close(firstClosed)
		for {
			if _, _, err := first.ReadMessage(); err != nil {
				return
			}
		}
	}()
	_ = first.SetReadDeadline(time.Time{})

	second := dialWS(t, ts.URL, code, token)
	defer second.Close()
	readUntilType(t, second, protocol.FrameWelcome, 2*time.Second)

	members := readUntilType(t, second, protocol.FrameMembers, 2*time.Second)
	list, _ := members["members"].([]interface{})
	if len(list) != 1 {
		t.Fatalf("members length = %d, want 1", len(list))
	}
	m, _ := list[0].(map[string]interface{})
	if m["connected"] != true {
		t.Fatalf("reconnected member connected = %v, want true", m["connected"])
	}

	select {
	case <-firstClosed:
	case <-time.After(2 * time.Second):
		t.Fatal("old socket was not closed on reconnect")
	}
}

func TestChatAndReactionFlow(t *testing.T) {
	prevRate := config.ChatRatePerSecond
	config.ChatRatePerSecond = 10
	t.Cleanup(func() { config.ChatRatePerSecond = prevRate })
	ts := setupTestServer()
	defer ts.Close()

	_, created := postJSONMap(t, ts.URL, "/api/parties", "", map[string]string{
		"userId": "u_chat", "deviceId": "d_chat", "displayName": "Chatter",
	})
	code := created["code"].(string)
	token := created["token"].(string)

	ws := dialWS(t, ts.URL, code, token)
	defer ws.Close()
	readUntilType(t, ws, protocol.FrameWelcome, 2*time.Second)

	if err := ws.WriteJSON(map[string]interface{}{
		"type": protocol.FrameChat,
		"text": "  hello\n\tworld  ",
	}); err != nil {
		t.Fatalf("send chat: %v", err)
	}
	chat := readUntilType(t, ws, protocol.FrameChat, 2*time.Second)
	msg, _ := chat["message"].(map[string]interface{})
	if msg["text"] != "hello world" {
		t.Errorf("chat text = %q, want sanitized %q", msg["text"], "hello world")
	}
	if msg["displayName"] != "Chatter" {
		t.Errorf("chat displayName = %v", msg["displayName"])
	}

	if err := ws.WriteJSON(map[string]interface{}{
		"type":  protocol.FrameReaction,
		"emoji": "🔥",
	}); err != nil {
		t.Fatalf("send reaction: %v", err)
	}
	reaction := readUntilType(t, ws, protocol.FrameReaction, 2*time.Second)
	if reaction["emoji"] != "🔥" || reaction["by"] != "Chatter" {
		t.Errorf("unexpected reaction frame: %v", reaction)
	}

	// Oversized messages are refused with a readable error, not stored.
	previousMax := config.ChatMaxLength
	config.ChatMaxLength = 5
	t.Cleanup(func() { config.ChatMaxLength = previousMax })
	if err := ws.WriteJSON(map[string]interface{}{
		"type": protocol.FrameChat,
		"text": "too long for the limit",
	}); err != nil {
		t.Fatalf("send long chat: %v", err)
	}
	errFrame := readUntilType(t, ws, protocol.FrameError, 2*time.Second)
	if errFrame["error"] != "message_too_long" {
		t.Errorf("long chat error = %v, want message_too_long", errFrame["error"])
	}

	// The snapshot carries the one accepted message for clients joining later.
	req, _ := http.NewRequest(http.MethodGet, ts.URL+"/api/parties/"+code, nil)
	req.Header.Set("Authorization", "Bearer "+token)
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("GET party: %v", err)
	}
	defer res.Body.Close()
	var snapshot map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&snapshot)
	chatList, _ := snapshot["chat"].([]interface{})
	if len(chatList) != 1 {
		t.Fatalf("snapshot chat length = %d, want 1", len(chatList))
	}
}
