# Architecture Rules

## Layers

1. **Swing UI** — panels, dialogs, actions. No business/crypto logic here; delegate to
   support/worker classes.
2. **Support/worker layer** — `*Support`, `*Worker`, `crypto/` package. Testable without
   a display; no Swing types in their signatures. `TheCoreKnowsNoWindowTest` holds it for the
   packages it lists: no type of Swing or AWT in their compiled classes (#1436).
3. **Libraries** — mystic-crypt, crypt-data, crypt-api, BouncyCastle. All crypto
   primitives come from here.

**Search the family before writing anything, not only for crypto.** Algorithm names and key
formats are in crypt-api (`KeyPairGeneratorAlgorithm`, `HashAlgorithm`, `KeyFormat`), key readers,
PEM/DER and hex in crypt-data (`HexExtensions`), signing, Shamir and password hashing in
mystic-crypt, checksums in checksum-up, trees in gen-tree, the model-backed Swing components in
swing-model-components and its siblings. This application is a CONSUMER: here the family comes
first and the JDK second, which is the opposite of `library-first.md` inside mystic-crypt, where
the JDK comes first because a library cannot depend on itself. Confusing the two is how a consumer
reinvents what it already ships with. Where a library almost fits, use it and report the gap there
(`mystic-crypt#149`, `crypt-data#51` were both found this way); a workaround carries a comment
naming the issue. A dependency used directly is declared directly.

## Plugin-first

New features ALWAYS belong in an internal plugin under `plugins/{name}-plugin/`, unless
they touch the core (vault open/save/format, sign-in, main frame/menu shell, settings
infrastructure). Each plugin brings its own submenu, its own settings, and may contribute
CLI commands. The Makefile target list (`plugins:`) is the canonical plugin inventory -
a new plugin is added there, to the izpack installer config, and to the test wiring in
the same change. One deliberate exception: `menu-designer` edits the application's own
menu bar, is development tooling, and is built and tested but NOT shipped by the
installer; it appears in the menu only with `-Dmystic.crypt.ui.menu.designer=true`.

## CLI is a backlink to the library

`--cli` delegates to the mystic-crypt library's root command (picocli). New CLI
capability is implemented in the mystic-crypt LIBRARY first (separate repo, separate
release cycle), then consumed here — never forked or duplicated into the UI. Do not
change library code from inside this repo.

## Plugin settings visibility

Every plugin setting MUST either be editable in the plugin's settings UI, or be marked
INTERNAL (debug/tuning only). Hidden settings that change user-visible behavior are
forbidden. Dead settings (fields the code never reads) are forbidden: when adding a
setting, verify the code reads it; when removing a feature, remove its settings with it.

## Every panel holds its state in a model

Swing components in this application are model backed: `JMTextField`, `JMPasswordField`,
`JMCheckBox`, `JMComboBox`, `JMSpinner` from swing-model-components, bound to one model
object per panel, so the panel's state is readable at any moment and every edit updates
it. A combo box over an enum uses `EnumComboBoxModel` rather than a hand built array.

Reading values out of components when a button is pressed is the pattern this replaces:
it scatters the state across the widgets and makes it unreachable from anywhere else -
tests, the command line side, a second panel. New panels are written this way; a panel
that is touched for another reason is converted while it is open (Boy Scout).

## Architectural decisions

Before implementing a larger architectural decision, check ROADMAP/open issues and
recent journal/PRs for already-planned work in the area. On a conflict between a user
instruction and documented planning: STOP and ask which applies. Never build parallel
systems already slated for replacement. Changing an architectural decision (e.g. vault
format, plugin mechanism, XML persistence) requires asking first.
