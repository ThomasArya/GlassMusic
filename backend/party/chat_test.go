package party

import (
	"strings"
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/config"
)

func TestPartyChatIsSanitizedAndBounded(t *testing.T) {
	prevMax := config.ChatMaxMessages
	config.ChatMaxMessages = 2
	t.Cleanup(func() { config.ChatMaxMessages = prevMax })

	p := NewParty("CHAT01")
	member, err := p.Join("u1", "d1", "Alice", nil, "")
	if err != nil {
		t.Fatalf("join: %v", err)
	}

	for _, text := range []string{"  first\nline ", "second", "  third\t"} {
		if _, err := p.AddChat(member, text); err != nil {
			t.Fatalf("AddChat(%q): %v", text, err)
		}
	}
	if len(p.Chat) != 2 {
		t.Fatalf("chat history length = %d, want bounded 2", len(p.Chat))
	}
	if p.Chat[0].Text != "second" || p.Chat[1].Text != "third" {
		t.Fatalf("chat history kept wrong messages: %+v, %+v", p.Chat[0], p.Chat[1])
	}
	if _, err := p.AddChat(member, " \n\t "); err == nil {
		t.Fatalf("blank message was accepted")
	}
	pe, ok := func() (*PartyError, bool) {
		_, err := p.AddChat(member, " \n\t ")
		if err == nil {
			return nil, false
		}
		e, ok := err.(*PartyError)
		return e, ok
	}()
	if !ok || pe.Code != "empty_message" || pe.Status != 422 {
		t.Fatalf("blank message error = %v, want empty_message 422", pe)
	}
}

func TestChatMessageLengthAndReactionValidation(t *testing.T) {
	prevMax := config.ChatMaxLength
	config.ChatMaxLength = 10
	t.Cleanup(func() { config.ChatMaxLength = prevMax })

	p := NewParty("CHAT02")
	member, _ := p.Join("u1", "d1", "Alice", nil, "")
	if _, err := p.AddChat(member, strings.Repeat("a", 11)); err == nil {
		t.Fatalf("oversized chat accepted")
	}

	for _, good := range []string{"🔥", "🎉🎶", "gg"} {
		if got, err := SanitizeReaction(good); err != nil || got != good {
			t.Errorf("SanitizeReaction(%q) = %q, %v", good, got, err)
		}
	}
	for _, bad := range []string{"", "   ", strings.Repeat("x", 17), "bad\nreaction"} {
		if _, err := SanitizeReaction(bad); err == nil {
			t.Errorf("SanitizeReaction(%q) unexpectedly accepted", bad)
		}
	}
}

func TestChatRateBudgetRefills(t *testing.T) {
	prev := config.ChatRatePerSecond
	config.ChatRatePerSecond = 1
	t.Cleanup(func() { config.ChatRatePerSecond = prev })

	p := NewParty("CHAT03")
	member, _ := p.Join("u1", "d1", "Alice", nil, "")
	if !p.SpendChatBudget(member) {
		t.Fatalf("first chat within burst should be allowed")
	}
	if p.SpendChatBudget(member) {
		t.Fatalf("immediate second chat should be rate limited")
	}
}
