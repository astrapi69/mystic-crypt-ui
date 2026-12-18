# Test plan: [TOPIC] - PRIO [1|2|3|4]

- **PRIO**: [1|2|3|4]
- **Suites**: TS-nnnn, TS-nnnn
- **Issues**: #nnn, #nnn
- **Release smoke**: [the suites marked `(release smoke)`, or none]

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-nnnn [Suite name]

[One or two lines: what the suite guards, what it needs (a real file, a second screen, the
installed release), and what it must never touch.]

- [ ] TC-nnnn [What to do, and what is then to be seen.] - automated by
      `Class#method` (what the test drives), or manual only (the reason no machine does it)
- [ ] TC-nnnn [...]

> A topic file lives in a folder of its own under `docs/manual-tests/`, is written in English and
> is added to the table of the overview in the same change. A case is one checkbox line, and only
> that line defines its `TC-` number; a suite's heading defines its `TS-` number. A new case or
> suite takes the next free number (the overview shows how to find it); a number is never reused
> and never renumbered, and a case that falls away stays, marked `withdrawn`, with its reason.
