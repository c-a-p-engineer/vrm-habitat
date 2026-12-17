VRM Habitat 0.15.0 Preview 6 — Private Android preview
=====================================================

Preview 6 installs separately from previous preview builds. Import the desired VRM
again if using a previous preview. The application does not bundle Copipetan's
private VRM.

- Japanese bedroom: tatami, floor-level futon, shoji, andon lamp and room props.
- Sleep: VRM 1.0 blink or VRM 0.x blink blend shape; no facial close-up without
  a supported eyelid morph. Closed eyes remain steady through sleep until waking.
- Character reactions are local and short, suppressed for the lock screen.
- News is off by default. Opt in in the on-demand foreground chat panel.
  Only then can the panel request official Digital Agency and JAXA public feeds.
  No account, API key, posting, background fetching or location. See docs/resident-news.md.
- Garden visits can leave a leaf souvenir for the current day, stored locally.

Use the exact private source snapshot rather than a public master checkout
when continuing this version. The fix has not been published upstream.
The included Android SDK/JVM tests do not substitute for a physical phone check.
