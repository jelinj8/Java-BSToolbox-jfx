# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

BSToolbox-jfx is a JavaFX application framework built on top of `../BSToolbox` (common-java-utils). It provides reusable infrastructure for OpenJFX GUI applications: module lifecycle, session/rights management, declarative UI building, action binding, observable bean patterns, and UI state persistence.

## Build & Test

```bash
mvn clean install     # full build
mvn test              # run tests (JUnit 5 via Surefire)
mvn formatter:format  # reformat sources — run after every change to Java files
```

Java 21, JavaFX 21.0.9. Platform-specific JavaFX natives are activated via Maven profiles (`windows`, `linux`, `mac`).

Main test entry point: `cz.bliksoft.javautils.fx.test.FxTests`. The primary test (`UnusedMessagesKeysTest`) validates that all `*Messages.properties` keys are referenced in code/FXML and vice versa. Whitelist files exist for intentionally unused keys.

## Architecture

### Application Lifecycle

`BSAppJFX` is the JavaFX entry point. Call `BSAppJFX.init(app)` from `Application.start()` to initialize the framework — it stores the application instance, installs `Platform.exit()` as the shutdown hook, delegates to `BSApp.init()`, and sets `AnyImageLoader` as the default image loader. For non-JFX applications call `BSApp.init()` directly. `BSApp.init()` uses ServiceLoader-based `Modules` to load, init, and install app modules in priority order. `BaseAppModule` (priority -10000) is the core framework module.

Properties use a two-level hierarchy of XML-format `settings.xml` files: local (`~/.{appname}/settings.xml`) overrides global (`{workingDir}/.{appname}/settings.xml`). Environment-specific values are prefixed with `{configname}.{key}` (default config: `"default"`, set via `app.configname`).

Events (app close, user info change, messages) flow through a shared event bus.

### Permissions & Session

The permission/session model lives in the base library (`cz.bliksoft.javautils.app.permissions` in BSToolbox). `SessionManager` (abstract) provides the current `UserInfo` with its permission set. The default implementation (`DefaultUnrestrictedSessionManager`) grants all permissions. Subclass `Permission` and register via ServiceLoader or the XML filesystem `core/permissions` folder. Check with `Permissions.isAllowed(MyPermission.class)`.

### Action Framework

`IUIAction` is the core interface: bindable `enabled`, `visible`, `text`, `iconSpec`, `graphic`, `hint`, `accelerator` properties. `ActionBinder` wires actions to `ButtonBase`, `MenuItem`, `Hyperlink`, `MenuButton`, `SplitMenuButton`. `IUIActionWithSubactions` supports cascading menus.

`BasicAbsentContextUIAction` provides a ready-to-use base for actions that disable themselves when context is absent.

`UIActions` creates each `core/actions` node's action from the class named by the node (no-arg
constructor), or by its `class` attribute - then the node name is free (e.g. the action key) and
one class can serve several actions: an `IConfigurableUIAction` gets its node (`configure(node)`)
before its shortcut is applied and it is registered (under the `key` attribute, else its
`getKey()`). Used e.g. by BSToolbox-jfx-print's `PrintTaskAction` (one action per print task).

### Key Bindings

Keyboard shortcuts are loaded from the XML filesystem and applied to actions and controls at startup. There are two complementary mechanisms:

**1. Action shortcuts via `core/actions`**

When `UIActions` loads an action file from `core/actions`, it calls `ShortcutFileLoader.load(f)` on that file object. If the file (or a `<shortcut>` child) carries a `keys` attribute, the parsed `KeyCombination` is set on the action via `UIActionBase.setAccelerator(kc)`. Example file attribute:

```xml
<file name="com.example.MyAction" keys="Ctrl+S" />
```

**2. Standalone shortcut files via `core/key-bindings`**

Any code can look up an optional shortcut from `core/key-bindings/{subpath}` by calling `ShortcutFileLoader.loadFromKeyBindings(subpath)`. The file at that path must have a `keys` attribute. If the file is absent the method returns `null` and logs a `DEBUG` message. This is used by:

- `UIActionBase.of(key, text, iconSpec, shortcutFolder, runnable)` — looks up `shortcutFolder + "/" + key`
- Multivalue editors (`ListEditor`, `KeyValueEditor`, `TreeEditor`) — look up paths under `multivalue-editors/` with hardcoded fallback key codes
- Inline cell editors of the multivalue editors get their focus through `multivalue.EditorFocus`
  (`requestLater` / `request`), never a bare `Platform.runLater(editor::requestFocus)`: a cell's
  editor has no skin yet at that point, and an editable `ComboBox` focused before its skin exists
  takes typing but draws no text caret (it only switches the caret on when its focus changes with
  the skin present). `EditorFocus` waits for the skin. Applies to `ValueTableCell`, `ListValueCell`,
  `KeyTableCell` and `TreeValueCell`; checked by screenshots of a `KeyValueEditor` (value column
  with an editable-combo provider, and the key column's own combo): no caret before, blinking caret
  after. A provider's editor that is a container *around* a combo is not covered - only the node
  the provider returns is handled.

Built-in defaults (defined in `BSAppUI.xml`):

| Path | Default key |
|---|---|
| `multivalue-editors/add` | `Insert` |
| `multivalue-editors/preview` | `F3` |
| `multivalue-editors/remove` | `Delete` |

**3. Shortcut syntax**

Keys are parsed by JavaFX `KeyCombination.keyCombination(String)`. Examples: `"Ctrl+S"`, `"Shortcut+N"`, `"Ctrl+Shift+Delete"`, `"F3"`, `"Insert"`. `Shortcut` is the platform-native modifier (Ctrl on Windows/Linux, Cmd on macOS). Key sequences (chord bindings) are not supported — each binding is a single key combination.

**4. Runtime wiring — `AcceleratorManager`**

`AcceleratorManager` installs action accelerators into a JavaFX `Scene.getAccelerators()` map. It tracks `acceleratorProperty()` changes live, and gates execution on both `enabledProperty()` and `visibleProperty()` — a shortcut only fires when the action is both visible and enabled. Bind an action with `AcceleratorManager.bind(action)` after calling `attach(scene)`. Accelerators on `MenuItem` bindings are handled separately via `ActionBinder.bind(MenuItem, IUIAction)`, which binds `mi.acceleratorProperty()` directly to the action's property.

### UI Builder

`FileLoader` (from BSToolbox xmlfilesystem) is extended for each JavaFX control type. Loaders exist for: standard controls (Button, Label, TextArea, ComboBox, etc.), layout panes (HBox, VBox, BorderPane, GridPane, AnchorPane, etc.), menus (MenuBar, MenuItem, ContextMenu), and FXML (delegates to `FXMLLoader` with optional controller override). UI structure is described in XML and assembled via these loaders.

**XmlFilesystem attribute format — critical:** In XmlFilesystem XML files, attributes of a node are `<attribute name="..." value="..."/>` child elements — NOT XML element attributes. The control type is the `name` attribute of the `<file>` element. Loader code reads values via `f.getAttribute("key", null)`, `f.getDouble("key", default)`, `f.getInteger("key", null)`, `f.getBool("key")`, `f.getLocalizedAttribute("key", null)`, etc. — all of which read from these child attribute nodes. A UI definition looks like:

```xml
<file name="HBox">
    <attribute name="spacing" value="10"/>
    <file name="Button">
        <attribute name="text" value="Submit"/>
        <attribute name="defaultButton" value="true"/>
    </file>
</file>
```

Never write `<HBox spacing="10">` — that is not valid XmlFilesystem UI definition syntax.

`Menu`/`MenuItem`/`CheckMenuItem`/`RadioMenuItem` attribute `mnemonic` (localizable): candidate
letters, the first one found in the text (case-insensitive) gets the `_` for JavaFX mnemonic
parsing (`ActionBinder.withMnemonic`). Works for a plain `text` and for a bound `action`
(`ActionBinder.bind(MenuItem, action, mnemonic)` - the action's text, shared with buttons, stays
unmarked). Several letters serve texts that change (`"xo"`: Maximalizovat / Obnovit); none found
→ no mnemonic (logged at DEBUG - common for translated texts).

**Context-bound components** (`app.ui.context`): any node, `Menu` or menu item can carry
`contextVisible` and/or `contextEnabled`. The value is a class name, or another context key. The
component is visible (a node also managed) / enabled only while a value of that key is in
`Context.getCurrentContext()`, e.g. a debug toolbar only while a graph editor is the active window's
context value. The same from code: `ContextBinder.bindVisible/bindEnabled(component, key)`, or
`ContextBinder.watch(key).present()`.
- Visibility conditions add up through `VisibilityConditions`: an action's visibility
  (`ActionBinder`), `contextVisible`, a menu's "any child visible" and a toolbar's auto-hide are
  ANDed instead of replacing each other. Binding `visibleProperty()` directly afterwards still
  replaces them all.
- The context holds a `ContextBinding` only weakly; the component keeps it alive.
- `ToolBar` auto-hide: a toolbar with items is visible (and managed) only while at least one item
  other than a `Separator` or an empty `Region`/`Pane` spacer is visible. Items added later count.
  Off with `autoHide="false"`, an explicit `visible`, or `contextVisible`; a toolbar empty at build
  time is left alone. From code: `UIComposer.bindToolBarVisibility(tb)`.
- `Separator` (loader `SeparatorFileLoader`, attribute `orientation`) places a line between groups of
  toolbar items.
- Menus filled by the context: a `Menu` with `contextItems="<key>"` asks the current context's
  `IMenuItemsProvider.menuItems(key)` each time it opens. The provider's items follow the menu's own
  items and replace those of the last opening; `emptyText` (default "(none)") shows, disabled, while
  there are none. From code: `MenuFileLoader.contextItems(menu, key, emptyText)`.
- `MessageStatus` (loader `MessageStatusFileLoader`): the status bar label (`MessageStatusProvider`)
  showing each `BSAppUI.showStatusMessage(...)` for a while.

**UI skeleton templates.** `app/ui/skeleton_templates.xml` holds the panels of a usual main window,
empty, under `core/ui/skeleton`: `menubar` (`ui.skeleton.menubar`), `toolbar` (`ui.skeleton.toolbar`:
HBox slots `left` and `right` for ToolBars around a `middle` filler), `statusbar`
(`ui.skeleton.statusbar`: slots `left` and `right` around a filler and the `message` label), and
`main` (`ui.skeleton.main`: a UIPane with the three linked in). BSAppUI.xml does not import it: an
app that wants it imports it with a root `<classpath path="cz/bliksoft/javautils/app/ui/skeleton_templates.xml"/>`
before using it, links a part or `main` (`<symlink name="main" type="UIPane" target-id="ui.skeleton.main">`
with its own `title`, `iconBase`, sizes as nested attributes) and adds its items into the skeleton's
paths (`core/ui/skeleton/toolbar/left/...`), placed by `position`. A link shares its target's
children, so the items show in every link to the part. Declare the type on a link: links take it from
the target only since BSToolbox 0.14. Test: `SkeletonTemplatesTest`.

**Fragments: build, then finish in code.** `UIComposer.buildFragment(FileObject | path)` builds a
definition (e.g. under `core/ui/fragments/...`) the way `buildUI` does, but returns a `UIFragment`
instead of filling a stage: `root()` / `root(type)`, and the parts carrying an `id` through
`require(id, type)` (throws, naming the definition) or `get(id, type)` (`Optional`). The parts can
be reached before the fragment is in a scene, and menu items count too. Within one fragment an id
used twice fails the build. No accelerators are installed: bound actions use those of the window's
scene. The XML holds the layout; the owner's code adds the data, columns, item suppliers and actions.
- A window build gives the same: `UIComposer.buildUI(...)` returns its `UIFragment` (root = the
  scene's root), and `BSAppUI.getMainUI()` holds the main window's (`null` for an app-hosted root
  or without `/core/ui/main`). A module finishes the main window in its `install()`, which runs
  after every module's `init()` and so after the window is built. In a window an id may repeat (a
  fragment linked twice): `require`/`get` then refuse it as ambiguous and `getAll(id, type)` returns
  each part.
- Multivalue editors by type: `ListEditor` (`title`, `ordering`, `insertAfterSelection`),
  `TableListEditor` (the same plus `placeholder`), `KeyValueEditor` (`typedValues` - the
  constructor's typed value mode - `title`, `placeholder`, `ordering`, `keysEditable`,
  `inlineEditing`, `keysRestrictedToRegistry`, `dialogButton`). Attributes only: no columns, items
  or actions. A subclass goes in through `type="Class"` with a `class` attribute (BSToolbox
  `ClassFileLoader`: a `(FileObject)` constructor, or no-arg plus `IInitializeWithFileObject`).

```java
UIFragment f = UIComposer.buildFragment("core/ui/fragments/graph/resources");
TableListEditor<GraphResource> list = f.require("resources", TableListEditor.class);
list.addColumn("Name", 120, GraphResource::getName);
```

`MenuBar` attribute `useSystemMenuBar` (boolean): on macOS the menus go to the system menu bar
(JavaFX ignores it elsewhere, and for menus with a `CustomMenuItem`); auto-hide is then off on macOS.

`MenuBar` attribute `autoHideInFullScreen` (`MenuBarAutoHide`): while the stage is full screen the
bar is unmanaged (siblings take its space) and hidden; Alt (also Alt+mnemonic), F10 or the mouse at
the top edge shows it painted over its siblings. It stays sized while hidden - menu popups anchor
to the laid-out buttons and mnemonics fire only for visible nodes. It stays shown while
`MenuBarSkin` is in its (private) menu mode, read from the hover of the skin's menu buttons (also
set for a highlighted empty menu) after each key/click/focus/menu change - never tracked separately,
which would drift from the skin's state.

### Observable Beans & Status

`IStatusBean` tracks object lifecycle state: `INITIAL → NEW → SAVED ↔ MODIFIED`, plus `DETACHED`, `DELETED`, `DELETED_SAVED`. `IParentedStatusBean` propagates changes up to parent beans. `BasicBeanWrapper` wraps plain POJOs as observable beans. `ObjectStatus` renders state as SVG status badges.

### UI State Persistence

`FxStateManager` / `FxStateBinder` persist and restore window positions, sizes, `SplitPane` dividers, `TableView`/`TreeTableView` column widths. Bindings are registered per control; state is stored in properties files.

### Custom Controls

- **CodebookField**: dropdown/search field backed by a provider framework for fetching codebook data.
  Selector dialogs are owned by the field's window; a provider that shows a refine dialog from
  `identify` overrides `identify(text, refine, owner)` and owns the dialog by `owner`.
- **Dialog owners**: every dialog/alert/stage needs an owner - an ownerless one is a separate
  top-level window and on close the OS may activate another application instead of this one. Use
  `BSAppUI.getDialogOwner(node)` (node's window, else the main stage) / `getDialogOwner(window)`
  (fallback to the main stage), or `BSAppUI.ensureOwner(dialog)` right before showing (main stage
  when no owner was set). Outside BSAppUI (no main stage) these return/leave `null`.
- **BSDialogs** (`fx.controls.dialogs`): owner + localized buttons in one call.
  `BSDialogs.prepare(dialog, node|window)` (after adding the buttons) owns the dialog by the node's
  window (a popup's owner stage), else the focused stage, else the main stage, and replaces the
  standard `ButtonType`s with `BSButtonTypes` (`BSButtonTypes.localize(pane)`);
  `BSDialogs.alert(type, text, node|window, buttons...)` builds a headerless prepared Alert.
  Compare results with `BSButtonTypes.OK`, not `ButtonType.OK`. An owned dialog takes the owner's
  icon and stylesheets (theme).
- **ContextTabPane** (`fx.controls.tabs`, loader `type="ContextTabPane"`): tabs of documents whose
  selected tab is the current context. `getItemContext()` holds a `SingleContextHolder` with the
  selected tab's context, then `getOwnContext()` (the pane's values, e.g. a workspace's New/Open),
  so a tab's value wins. A tab's context: the content's `IContextProvider` context (or the content),
  then the pane's values for the tab.
  - `addTab(title|null, content)`: `null` binds the title to the content's `ITitleProvider`. The
    header graphic follows the tab context's `ITitleProvider.graphicProperty()`, else its
    `IIconSpecPropertyProvider` (kind and state as an overlay spec); the tooltip its
    `IHintProvider`.
  - Closing `setClosing`: `DISABLED` (only code, `closeTab`), `ENABLED` (default; a tab whose
    context has an `IClose` is closable while `getCloseEnabled()`, its × calls `close()` and the
    content calls `pane.closeTab(this)`; otherwise the pane's own `IClose` asks the content's
    `IVetoClose`), `FORCED` (always, no asking). The window's Close action finds the same `IClose`
    as the ×. `requestClose(content)`/`closeAll()` close as the × would; `setOnClosed` releases.
  - `IStackedComponent` contents get `afterPush`/`beforePop` on add/close. A tab removed and added
    back in one pulse (a reorder) is not closed.
  - Loader attributes `closing`, `side`, `tabDragPolicy`; child entries become tabs (title: `text`,
    else the content's `ITitleProvider`, else the entry name).
- **Editors**: basic object editors, collection editors, properties editors (under `fx.controls.editors`)
  - Multivalue `ListEditor` / `KeyValueEditor`: `setRemovable(predicate)` (item, resp. key) disables
    the remove button and key while the selected row may not be removed; `removeSelected()` removes the
    row (and so its value). A custom `setRemoveAction` (e.g. a confirmation) calls `removeSelected()`:
    removing from `getValues()`/`getItems()` never removes the row, the rows only feed the values. A
    move changes `ListEditor.getItems()` in one `setAll`, so listeners never see an item missing.
  - `KeyValueEditor.setKeyGraphic(key -> node)` shows something after a key (e.g. badges); a new node
    for each call, `null` for the key alone.
  - `TableListEditor` extends `ListEditor` with columns of its own (`addColumn(title, width, text[,
    tooltip])`, header shown, no inline editing): double-click, ENTER and Edit run the edit action; the
    list editing (add, remove, removability, ordering with drag and drop, copy/paste) is ListEditor's.
- **Forms**: `fx.controls.forms.ParametricFormPane` - a form built from `FormField`s (STRING, INT,
  DECIMAL - dot or comma, `Double` -, BOOLEAN, MULTILINE, COMBO, FONT, DATE - `DatePicker`,
  `LocalDate` -, DATETIME - `DatePicker` + `HH:mm` field, `LocalDateTime` -, CSVFILE, INFO, COMMENT,
  HIDDEN); `FormField.fromTemplate` reads a template's `{var|...}` definitions
  (`TemplateParameterUtils.parseFormParameters`: translated comments, `hint` lines attached to the
  preceding field). A field's `hint` (also `FormField.withHint` for fields built in code) is a
  tooltip of its title. Date defaults/`min..max` ranges are date expressions (`today+7`,
  `now-1h` - BSToolbox `TemplateDateValues`). An optional model (`setModel` /
  `setFields(fields, model)`, application data by field name) prefills the fields; a COMBO's
  options are replaced by the model's `<name>_options` (list, or map value → label; a FONT's only
  without printer fonts). Initial value: entered by the user before the rebuild (changed from what
  the field was built with) > model > default (`TemplateFormSupport.initialValue`, shared with
  StorageManager's web form). Used by StorageManager's print dialog and BSLabelDesigner.
- **Images**: SVG-aware image loading (JSVG), QR code support (ZXing - optional, `provided`: only
  `QRLabel` / `QRLabelFileLoader` / `QrCodeRenderer` touch it; an app using them declares
  `com.google.zxing:core` and credits it in its own `lib_credits`)
- **Validation**: form validation support integrated with controls

## Key Dependencies

| Dependency | Purpose |
|---|---|
| `common-java-utils` (BSToolbox) | Base utilities, xmlfilesystem, modules, events |
| ControlsFX 11.2.3 | Extended JavaFX controls |
| JSVG | SVG rendering for icons/status badges |
| ZXing (optional, `provided`) | QR code generation |
| Log4j2 | Logging |
| JAXB | XML serialization |
