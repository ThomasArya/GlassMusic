package party

import (
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/clock"
	"github.com/KabirSinghBhatia/BitChord/backend/config"
)

func TestSweepDetailedReportsExpiredParties(t *testing.T) {
	s := NewPartyStore()
	p, err := s.CreateWithLimits(10, 5)
	if err != nil {
		t.Fatalf("create: %v", err)
	}
	if _, err := p.Join("u1", "d1", "Alice", nil, ""); err != nil {
		t.Fatalf("join: %v", err)
	}

	now := clock.NowMs()
	changed, expired := s.SweepDetailed(now)
	if len(changed) != 0 || len(expired) != 0 {
		t.Fatalf("fresh party swept: changed=%d expired=%d", len(changed), len(expired))
	}

	p.Lock()
	p.CreatedAtMs = now - config.PartyMaxAgeMs - 1
	p.Unlock()

	changed, expired = s.SweepDetailed(now)
	if len(changed) != 0 || len(expired) != 1 || expired[0].Code != p.Code {
		t.Fatalf("expired party not reported: changed=%d expired=%v", len(changed), expired)
	}
	if s.Len() != 0 {
		t.Fatalf("expired party still in store: %d", s.Len())
	}
}
