package cz.bliksoft.javautils.app.ui;

import java.util.concurrent.CountDownLatch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.controlsfx.dialog.ProgressDialog;

import cz.bliksoft.javautils.StringUtils;
import cz.bliksoft.javautils.app.BSAppJFX;
import cz.bliksoft.javautils.app.events.AppClosedEvent;
import cz.bliksoft.javautils.app.events.MessageEvent;
import cz.bliksoft.javautils.app.events.TryCloseEvent;
import cz.bliksoft.javautils.app.ui.actions.UIActions;
import cz.bliksoft.javautils.app.ui.builder.AcceleratorManager;
import cz.bliksoft.javautils.app.ui.builder.UIComposer;
import cz.bliksoft.javautils.app.ui.builder.UIFragment;
import cz.bliksoft.javautils.app.ui.interfaces.IStackedComponent;
import cz.bliksoft.javautils.app.ui.utils.StageAutoSizer;
import cz.bliksoft.javautils.app.ui.utils.state.FxStateManager;
import cz.bliksoft.javautils.app.ui.utils.state.binders.StageStateBinder;
import cz.bliksoft.javautils.context.AbstractContextListener;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.context.ContextChangedEvent;
import cz.bliksoft.javautils.context.ContextSearchResult;
import cz.bliksoft.javautils.context.IContextProvider;
import cz.bliksoft.javautils.context.events.EventListener;
import cz.bliksoft.javautils.context.holders.StackedContextHolder;
import cz.bliksoft.javautils.fx.VersionInfo;
import cz.bliksoft.javautils.fx.tools.IconspecUtils;
import cz.bliksoft.javautils.fx.tools.ImageUtils;
import cz.bliksoft.javautils.images.svg.SvgConverter;
import cz.bliksoft.javautils.fx.tools.Styling;
import cz.bliksoft.javautils.modules.ModuleBase;
import cz.bliksoft.javautils.modules.Modules;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import cz.bliksoft.javautils.xmlfilesystem.FileSystem;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.Event;
import javafx.geometry.Dimension2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;

public class BSAppUI extends ModuleBase {
	static Logger log = null;

	public static final String CTX_MAIN_COMPONENT = "MainDesktopComponent"; //$NON-NLS-1$

	public static final String CTX_MAIN_TITLE = "MainTitle"; //$NON-NLS-1$
	public static final String CTX_MAIN_SUBTITLE = "MainSubtitle"; //$NON-NLS-1$

	public static final String FS_UI_ROOT = "/core/ui"; //$NON-NLS-1$

	public static final String PROP_THEME = "ui.theme"; //$NON-NLS-1$

	public static final String PROP_UI_SCALE = "ui.scale"; //$NON-NLS-1$

	public static final String PROP_DPI_SCALE = "ui.dpiScale"; //$NON-NLS-1$

	private static Context uiContext = new Context("global UI context");

	private static StackedContextHolder uiContextHolder = null;

	public static Context getUIContext() {
		return uiContext;
	}

	private static Stage mainStage = null;

	/**
	 * Whether a main window was built from a {@code /core/ui/main} definition. When
	 * {@code false} (no main-window definition) BSAppUI leaves the stage to the
	 * hosting app: it neither shows a window nor wires the stage title/state/close.
	 */
	private static boolean mainUiBuilt = false;

	/**
	 * The main window as built from {@code /core/ui/main}; see
	 * {@link #getMainUI()}.
	 */
	private static UIFragment mainUI = null;

	/**
	 * The main window built from the {@code /core/ui/main} definition, with its
	 * parts by {@code id}, so a module can finish what the definition lays out -
	 * typically in its {@code install()}, which runs once every module has been
	 * initialized and the window built.
	 *
	 * @return the built main window; {@code null} before it is built, and when the
	 *         app hosts its own root ({@link #init(Application, Stage, Node)}) or
	 *         defines no main window
	 */
	public static UIFragment getMainUI() {
		return mainUI;
	}

	/**
	 * Externally-built main UI root supplied via
	 * {@link #init(Application, Stage, Node)}. When set, it is hosted on the stage
	 * (scene + accelerators + stage state/title) instead of building one from a
	 * {@code /core/ui/main} definition.
	 */
	private static Node externalRoot = null;

	private static String originalTitle = null;
	private static String mainTitle = null;
	private static String mainSubtitle = null;

	// public SimpleObjectProperty<Node> rootNode = new
	// SimpleObjectProperty<Node>();
	public static BorderPane mainPane = null;

	/** Saved state of the main window's components with a state key. */
	private final FxStateManager mainState = new FxStateManager("@main");

	/**
	 * Sets the primary stage. Called once by the application entry point before
	 * {@link #init}.
	 */
	public static void setStage(Stage stage) {
		mainStage = stage;
	}

	/** Returns the primary application stage. */
	public static Stage getStage() {
		return mainStage;
	}

	/**
	 * Owner window for a dialog opened from {@code node}: the window of the node's
	 * scene, else the main stage. A dialog without an owner is a separate top-level
	 * window - when it closes, the OS may activate another application instead of
	 * this one.
	 *
	 * @param node the node opening the dialog; {@code null} = main stage
	 * @return the owner, {@code null} only when there is no main stage either
	 */
	public static Window getDialogOwner(Node node) {
		Window w = (node != null && node.getScene() != null) ? node.getScene().getWindow() : null;
		return getDialogOwner(w);
	}

	/**
	 * @param owner a known owner, may be {@code null}
	 * @return {@code owner}, or the main stage when it is {@code null}
	 */
	public static Window getDialogOwner(Window owner) {
		return owner != null ? owner : mainStage;
	}

	/**
	 * Gives a not-yet-shown dialog without an owner the main stage as its owner; an
	 * owner set before (by {@code initOwner}) is kept.
	 */
	public static void ensureOwner(Dialog<?> dialog) {
		if (dialog != null && dialog.getOwner() == null && mainStage != null && !dialog.isShowing()) {
			try {
				dialog.initOwner(mainStage);
			} catch (IllegalStateException e) {
				// already shown before - the owner can no longer be set
			}
		}
	}

	/**
	 * Gives a not-yet-shown stage without an owner the main stage as its owner; an
	 * owner set before (by {@code initOwner}) is kept.
	 */
	public static void ensureOwner(Stage stage) {
		if (stage != null && stage != mainStage && stage.getOwner() == null && mainStage != null
				&& !stage.isShowing()) {
			try {
				stage.initOwner(mainStage);
			} catch (IllegalStateException e) {
				// already shown before - the owner can no longer be set
			}
		}
	}

	/**
	 * Ensures {@code window} is fully visible on screen: moves it inside the
	 * screen's visual bounds when it overlaps a border, and shrinks it first when
	 * it is larger than the screen (e.g. bounds saved on a big monitor restored on
	 * a 1280x720 display). No-op when the window already fits.
	 *
	 * <p>
	 * A window fully contained in the union of all screens is considered fitting,
	 * so multi-monitor layouts (window spanning screens) are left untouched.
	 * Otherwise the window is fitted to the screen it overlaps the most (primary
	 * screen when it overlaps none). Called automatically by
	 * {@code StageStateBinder.restore()} for non-maximized windows.
	 *
	 * @param window the window (stage or dialog window) to fit; {@code null} is
	 *               ignored
	 */
	/**
	 * Safety gap reserved at the top of a screen's visual bounds when clamping a
	 * window's Y position. Some window managers draw the title bar outside the
	 * bounds {@code Window.getY()}/{@code getHeight()} report to the app — e.g.
	 * labwc's server-side decorations (this app's default desktop, under
	 * Wayland/XWayland) don't appear to be reflected in those properties at all.
	 * Clamping a window flush to {@code getMinY()} in that case still leaves the
	 * (unreported) title bar off-screen, out of reach to drag the window back
	 * down. Reserving this margin keeps it reachable even though we can't
	 * measure the real decoration height from here.
	 */
	private static final double TOP_CHROME_MARGIN_PX = 32;

	public static void fitToScreen(javafx.stage.Window window) {
		if (window == null)
			return;

		double x = window.getX();
		double y = window.getY();
		double w = window.getWidth();
		double h = window.getHeight();
		if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(w) || !Double.isFinite(h) || w <= 0
				|| h <= 0)
			return;

		java.util.List<Screen> screens = Screen.getScreens();
		if (screens.isEmpty())
			return;

		// Fully inside the union of all screens = fits (keeps windows spanning
		// multiple monitors untouched).
		double unionMinX = Double.POSITIVE_INFINITY, unionMinY = Double.POSITIVE_INFINITY;
		double unionMaxX = Double.NEGATIVE_INFINITY, unionMaxY = Double.NEGATIVE_INFINITY;
		for (Screen s : screens) {
			Rectangle2D b = s.getVisualBounds();
			unionMinX = Math.min(unionMinX, b.getMinX());
			unionMinY = Math.min(unionMinY, b.getMinY());
			unionMaxX = Math.max(unionMaxX, b.getMaxX());
			unionMaxY = Math.max(unionMaxY, b.getMaxY());
		}
		if (x >= unionMinX && y >= unionMinY + TOP_CHROME_MARGIN_PX && x + w <= unionMaxX && y + h <= unionMaxY)
			return;

		// Fit to the screen the window overlaps the most; primary when none.
		Screen target = Screen.getPrimary();
		double bestOverlap = 0;
		for (Screen s : screens) {
			Rectangle2D b = s.getVisualBounds();
			double ow = Math.min(x + w, b.getMaxX()) - Math.max(x, b.getMinX());
			double oh = Math.min(y + h, b.getMaxY()) - Math.max(y, b.getMinY());
			double overlap = Math.max(0, ow) * Math.max(0, oh);
			if (overlap > bestOverlap) {
				bestOverlap = overlap;
				target = s;
			}
		}

		Rectangle2D vb = target.getVisualBounds();
		double minW = window instanceof Stage stage ? stage.getMinWidth() : 0;
		double minH = window instanceof Stage stage ? stage.getMinHeight() : 0;
		Rectangle2D fit = computeFitBounds(x, y, w, h, minW, minH, vb);

		if (fit.getWidth() != w)
			window.setWidth(fit.getWidth());
		if (fit.getHeight() != h)
			window.setHeight(fit.getHeight());

		// setWidth/setHeight can still clamp further than the minW/minH read above
		// if it's stale — e.g. StageAutoSizer recomputing the real minimum
		// concurrently. Re-read the ACTUAL resulting size before positioning: using
		// our own (possibly smaller) computed width/height here would position the
		// window as if it were that size, while it actually renders larger and
		// spills off the screen edge.
		double actualW = window.getWidth();
		double actualH = window.getHeight();
		double newX = Math.max(vb.getMinX(), Math.min(x, vb.getMaxX() - actualW));
		double newY = Math.max(vb.getMinY() + TOP_CHROME_MARGIN_PX, Math.min(y, vb.getMaxY() - actualH));

		if (newX != x)
			window.setX(newX);
		if (newY != y)
			window.setY(newY);
	}

	/**
	 * Pure geometry for {@link #fitToScreen}: reduces {@code w}/{@code h} only as
	 * far as needed to fit inside {@code target} (a screen's visual bounds) — never
	 * below {@code minW}/{@code minH}. The minimum is a floor the window can't go
	 * below (JavaFX itself won't allow it), not a target to shrink to: when the
	 * screen is roomy enough, the result is the screen-constrained size, not the
	 * minimum. Only when {@code minW}/{@code minH} themselves exceed the screen
	 * does the result exceed it too — unavoidable without clipping content.
	 * Package-private so it's unit-testable without a live {@code Stage}/JavaFX
	 * toolkit.
	 */
	static Rectangle2D computeFitBounds(double x, double y, double w, double h, double minW, double minH,
			Rectangle2D target) {
		double targetW = Math.max(minW, Math.min(w, target.getWidth()));
		double targetH = Math.max(minH, Math.min(h, target.getHeight()));
		double targetX = Math.max(target.getMinX(), Math.min(x, target.getMaxX() - targetW));
		double targetY = Math.max(target.getMinY(), Math.min(y, target.getMaxY() - targetH));
		return new Rectangle2D(targetX, targetY, targetW, targetH);
	}

	/**
	 * {@link #fitToScreen(javafx.stage.Window)} convenience for dialogs — fits the
	 * dialog's window. Call after the dialog is shown (or from {@code setOnShown}),
	 * when the window exists and has its final size.
	 *
	 * @param dialog the dialog to fit; {@code null} or not-yet-shown is ignored
	 */
	public static void fitToScreen(Dialog<?> dialog) {
		if (dialog == null || dialog.getDialogPane() == null || dialog.getDialogPane().getScene() == null)
			return;
		fitToScreen(dialog.getDialogPane().getScene().getWindow());
	}

	@Override
	public int getModuleLoadingOrder() {
		return -8000;
	}

	/**
	 * Reads the {@value #PROP_DPI_SCALE} local/global property and, if present,
	 * applies it as the Glass display-scale override ({@code glass.win.uiScale} /
	 * {@code glass.gtk.uiScale}). Glass only reads these once, at JavaFX toolkit
	 * init, so this must be called from {@code main()} — before
	 * {@code Application.launch(...)} — never from {@code Application.start()},
	 * which runs too late to have any effect. Requires {@link BSAppJFX#setAppName}
	 * to have already been called, since property resolution needs the app name.
	 *
	 * @return the resolved scale value if an override was applied, or {@code null}
	 *         if {@value #PROP_DPI_SCALE} wasn't set
	 */
	public static String applyDpiOverrideFromSettings() {
		Object dpiScale = BSAppJFX.getProperty(PROP_DPI_SCALE);
		if (dpiScale == null)
			return null;
		String value = dpiScale.toString();
		System.setProperty("glass.win.uiScale", value); //$NON-NLS-1$
		System.setProperty("glass.gtk.uiScale", value); //$NON-NLS-1$
		return value;
	}

	/**
	 * Initialises the UI application framework. Sets the primary stage, registers
	 * BSAppUI as a module, and delegates to {@link BSAppJFX#init}. Must be called
	 * once from {@code Application.start()} before any other BSAppUI call.
	 */
	public static void init(Application app, Stage stage) {
		setStage(stage);
		Modules.autoloadModule(BSAppUI.class);
		BSAppJFX.init(app);
	}

	/**
	 * As {@link #init(Application, Stage)}, but hosts an <em>externally-built</em>
	 * UI {@code root} on the primary stage instead of composing one from a
	 * {@code /core/ui/main} definition. BSAppUI still applies the framework
	 * bindings to it: it wraps the root in a {@link Scene}, binds the registered
	 * action accelerators, restores/persists window state, wires the close handler,
	 * and shows the stage. Use this when the app builds its own root UI but still
	 * wants the standard window behaviour. A non-{@code null} {@code root} takes
	 * precedence over any {@code /core/ui/main} definition.
	 *
	 * @param app   the running JavaFX application
	 * @param stage the primary stage
	 * @param root  the app-built root node to host, or {@code null} to fall back to
	 *              a {@code /core/ui/main} definition (same as
	 *              {@link #init(Application, Stage)})
	 */
	public static void init(Application app, Stage stage, Node root) {
		externalRoot = root;
		init(app, stage);
	}

	@Override
	public void init() {
		log = LogManager.getLogger();

		FileObject mainNode = null;
		FileObject uiRoot = FileSystem.getRoot().getFile(FS_UI_ROOT);
		if (uiRoot != null) {
			String mainName = uiRoot.getAttribute("main", "main");
			mainNode = mainName.startsWith("/") ? FileSystem.getRoot().getFile(mainName) : uiRoot.getFile(mainName);
		}

		// theming + global CSS run regardless of a main-window definition, so an app
		// that hosts its own stage still gets the theme/icon styling
		if (mainNode != null) {
			String theme = mainNode.getAttribute("theme");
			if (theme != null) {
				switch (theme.toUpperCase()) {
				case "LIGHT" -> Styling.setThemeMode(Styling.ThemeMode.LIGHT);
				case "DARK" -> Styling.setThemeMode(Styling.ThemeMode.DARK);
				case "SYSTEM" -> Styling.setThemeMode(Styling.ThemeMode.SYSTEM);
				}
			}
		}
		Object localThemeObj = BSAppJFX.getProperty(PROP_THEME);
		if (localThemeObj != null) {
			switch (localThemeObj.toString().toUpperCase()) {
			case "LIGHT" -> Styling.setThemeMode(Styling.ThemeMode.LIGHT);
			case "DARK" -> Styling.setThemeMode(Styling.ThemeMode.DARK);
			case "SYSTEM" -> Styling.setThemeMode(Styling.ThemeMode.SYSTEM);
			case "NONE" -> Styling.setThemeMode(Styling.ThemeMode.NONE);
			}
		}
		Object uiScaleObj = BSAppJFX.getProperty(PROP_UI_SCALE);
		if (uiScaleObj != null) {
			String uiScaleStr = uiScaleObj.toString().trim();
			try {
				Styling.setUiScale(Double.parseDouble(uiScaleStr));
				// pushed, not XML-declared, so icon sizes track the live ui.scale
				// setting at startup — see IconspecUtils.setVariable
				IconspecUtils.setVariable("ui-scale", uiScaleStr);
			} catch (NumberFormatException e) {
				log.warn("Invalid {} value: {}", PROP_UI_SCALE, uiScaleObj);
			}
		}

		Styling.installGlobalCss();

		FileObject colorsNode = FileSystem.getRoot().getFile(FS_UI_ROOT + "/colors/themes");
		if (colorsNode != null) {
			String themeName = Styling.getThemeMode() == Styling.ThemeMode.DARK ? "dark" : "light";
			FileObject themeColors = colorsNode.getFile(themeName);
			if (themeColors != null) {
				String stroke = themeColors.getAttribute("stroke");
				String fill = themeColors.getAttribute("fill");
				if (StringUtils.hasLength(stroke))
					SvgConverter.setDefaultStrokeColor(stroke);
				if (StringUtils.hasLength(fill))
					SvgConverter.setDefaultFillColor(fill);
			}
		}

		// host the main window: an externally-supplied root takes precedence; otherwise
		// compose one from a /core/ui/main definition. Either way the shared wiring
		// below (close/title/state/show) applies. With neither, the app owns the stage.
		// the scene is created at the saved content size: JavaFX lays it out at
		// its own size when shown, so the first layout is at the final size
		Dimension2D sceneSize = StageStateBinder.savedSceneSize("@main");
		if (mainStage != null && externalRoot != null) {
			Parent rootParent = externalRoot instanceof Parent p ? p : new StackPane(externalRoot);
			Scene scene = sceneSize != null ? new Scene(rootParent, sceneSize.getWidth(), sceneSize.getHeight())
					: new Scene(rootParent);
			mainStage.setScene(scene);
			AcceleratorManager accelerators = new AcceleratorManager();
			accelerators.attach(scene);
			UIActions.bindAll(accelerators);
			StageAutoSizer.install(mainStage);
			mainUiBuilt = true;
		} else if (mainStage != null && mainNode != null) {
			mainUI = UIComposer.buildUI(mainNode, mainStage, sceneSize);
			StageAutoSizer.install(mainStage);
			mainUiBuilt = true;
		}

		uiContextHolder = new StackedContextHolder("UI StackedContextHolder");
		uiContextHolder.push(new Context("UI root context"));
		uiContext.addContext(uiContextHolder);

		Context.setCurrentContext(uiContext);

		// stage title/state/close wiring applies only to a BSAppUI-built main window;
		// when the app hosts its own content we leave its stage untouched
		if (mainUiBuilt) {
			mainStage.setOnCloseRequest(event -> {
				TryCloseEvent.fire("Window closing");
				event.consume();
			});

			originalTitle = mainStage.getTitle();

			Context.getCurrentContext()
					.addContextListener(new AbstractContextListener<String>(CTX_MAIN_TITLE, "Main window title") {
						@Override
						public void fired(ContextChangedEvent<String> event) {
							mainTitle = event.getNewValue();
							updateStageTitle();
						}
					}, true);

			Context.getCurrentContext()
					.addContextListener(new AbstractContextListener<String>(CTX_MAIN_SUBTITLE, "Main window subtitle") {
						@Override
						public void fired(ContextChangedEvent<String> event) {
							mainSubtitle = event.getNewValue();
							updateStageTitle();
						}
					}, true);

			if (mainPane != null) {
				Context.getCurrentContext().addContextListener(
						new AbstractContextListener<Node>(CTX_MAIN_COMPONENT, "Main component switcher") {

							@Override
							public void fired(ContextChangedEvent<Node> event) {
								Node old = mainPane.getCenter();
								if (old != null)
									mainState.persistState(old);
								mainPane.setCenter(null);
								if (event.isNewNotNull()) {
									mainState.restoreState(event.getNewValue());
									mainPane.setCenter(event.getNewValue());
								}
								StageAutoSizer.autoSize();
							}
						});
			}

			// before show() (install()), so the window opens at its saved bounds
			StageStateBinder.restoreNow(mainStage, "@main");
			// components with a state key (XML attribute stateKey)
			if (mainStage.getScene() != null)
				mainState.restoreState(mainStage.getScene().getRoot());

			// StageStateBinder.restore() above has no matching save — nothing
			// previously persisted the main window's position/size back on close.
			// AppClosedEvent fires once TryCloseEvent is confirmed (not vetoed),
			// while mainStage is still fully valid, so this captures the final
			// bounds before Platform.exit() (installed as the before-exit hook by
			// BSAppJFX.init()) tears the window down.
			Context.getRoot().addEventListener(new EventListener<AppClosedEvent>(AppClosedEvent.class, "BSAppUI") {
				@Override
				public void fired(AppClosedEvent event) {
					if (mainStage.getScene() != null)
						mainState.persistState(mainStage.getScene().getRoot());
					StageStateBinder.save(mainStage, "@main");
				}
			});
		}
	}

	@Override
	public void install() {
		super.install();
		if (mainUiBuilt)
			mainStage.show();
	}

	/**
	 * Fires a {@link MessageEvent} with the given text into the current UI context
	 * (status bar).
	 */
	public static void showStatusMessage(String text) {
		MessageEvent e = new MessageEvent(text);
		Context.getCurrentContext().fireEvent(e);
	}

	/**
	 * Fires a {@link MessageEvent} with an icon into the current UI context (status
	 * bar).
	 *
	 * @param icon icon resource name passed to {@link ImageUtils#getIconView}
	 */
	public static void showStatusMessage(String text, String icon) {
		MessageEvent e = new MessageEvent(text, ImageUtils.getIconView(icon));
		Context.getCurrentContext().fireEvent(e);
	}

	/**
	 * Fires a {@link MessageEvent} with an icon and an additional CSS style class.
	 *
	 * @param icon    icon resource name, or {@code null} for no icon
	 * @param fxClass CSS style class applied to the status bar entry
	 */
	public static void showStatusMessage(String text, String icon, String fxClass) {
		MessageEvent e = new MessageEvent(text, icon != null ? ImageUtils.getIconView(icon) : null, fxClass);
		Context.getCurrentContext().fireEvent(e);
	}

	/** Base task that exposes the protected update methods as public. */
	private abstract static class ProgressTask extends Task<Void> {
		@Override
		public void updateTitle(String title) {
			super.updateTitle(title);
		}

		@Override
		public void updateMessage(String msg) {
			super.updateMessage(msg);
		}

		@Override
		public void updateProgress(double done, double total) {
			super.updateProgress(done, total);
		}
	}

	private static final class WorkingTask extends ProgressTask {
		private final CountDownLatch latch = new CountDownLatch(1);

		WorkingTask(String title) {
			updateTitle(title);
		}

		@Override
		protected Void call() throws Exception {
			latch.await();
			return null;
		}

		void complete() {
			latch.countDown();
		}
	}

	private static volatile Task<?> workingTask = null;
	private static volatile Dialog<?> workingDlg = null;

	/**
	 * Shows a modal indeterminate progress dialog and returns immediately. Call
	 * {@link #hideWorkingWheel()} to close it. While the dialog is open,
	 * {@link #setWorkingWheelTitle}, {@link #setWorkingWheelMessage},
	 * {@link #setWorkingWheelDetail}, and {@link #setWorkingWheelProgress} can be
	 * called from any thread to update it.
	 *
	 * @param title    window title bar text, or {@code null} to leave it empty
	 * @param subtitle initial dialog header text, live-updatable via
	 *                 {@link #setWorkingWheelMessage}
	 */
	public static void showWorkingWheel(String title, String subtitle) {
		WorkingTask task = new WorkingTask(subtitle);
		workingTask = task;
		Thread t = new Thread(task, "working-wheel");
		t.setDaemon(true);
		t.start();
		Platform.runLater(() -> {
			ProgressDialog dlg = new ProgressDialog(task);
			workingDlg = dlg;
			dlg.initOwner(mainStage);
			dlg.setTitle(title);
			dlg.getDialogPane().headerTextProperty().bind(task.titleProperty());
			dlg.show();
		});
	}

	/**
	 * Convenience overload; uses {@code subtitle} as the dialog header with no
	 * window title. See {@link #showWorkingWheel(String, String)}.
	 */
	public static void showWorkingWheel(String subtitle) {
		showWorkingWheel(null, subtitle);
	}

	/**
	 * Updates the window title bar of the active working-wheel dialog. Safe to call
	 * from any thread.
	 */
	public static void setWorkingWheelTitle(String title) {
		runOnFx(() -> {
			if (workingDlg != null)
				workingDlg.setTitle(title);
		});
	}

	/**
	 * Updates the header text of the active working-wheel dialog. Safe to call from
	 * any thread.
	 */
	public static void setWorkingWheelMessage(String message) {
		runOnFx(() -> {
			if (workingTask instanceof ProgressTask t)
				t.updateTitle(message);
		});
	}

	/**
	 * Updates the detail text (below the header, above the progress bar) of the
	 * active working-wheel dialog. Safe to call from any thread.
	 */
	public static void setWorkingWheelDetail(String detail) {
		runOnFx(() -> {
			if (workingTask instanceof ProgressTask t)
				t.updateMessage(detail);
		});
	}

	/**
	 * Updates the progress bar of the active working-wheel dialog. Pass
	 * {@code total=0} to revert to an indeterminate (spinning) bar. Safe to call
	 * from any thread.
	 */
	public static void setWorkingWheelProgress(int done, int total) {
		runOnFx(() -> {
			if (workingTask instanceof ProgressTask t)
				t.updateProgress(total == 0 ? -1 : done, total == 0 ? 1 : total);
		});
	}

	private static void updateStageTitle() {
		if (mainTitle == null && mainSubtitle == null) {
			mainStage.setTitle(originalTitle);
		} else {
			String t = mainTitle != null ? mainTitle : originalTitle;
			String s = mainSubtitle != null ? mainSubtitle : "";
			mainStage.setTitle(StringUtils.hasLength(s) ? t + " - " + s : t);
		}
	}

	private static void runOnFx(Runnable r) {
		if (Platform.isFxApplicationThread())
			r.run();
		else
			Platform.runLater(r);
	}

	/**
	 * Closes the dialog opened by {@link #showWorkingWheel}. No-op if no dialog is
	 * active.
	 */
	public static void hideWorkingWheel() {
		Task<?> t = workingTask;
		workingTask = null;
		workingDlg = null;
		if (t instanceof WorkingTask wt)
			wt.complete();
	}

	/**
	 * Runs {@code toRun} on a background thread behind a modal blocking progress
	 * dialog, then returns once the task finishes. {@code comment} is used as the
	 * dialog header (subtitle); the window title is left empty. Must be called from
	 * the FX thread.
	 *
	 * @see #executeWaiting(Runnable, String, String, String)
	 */
	public static void executeWaiting(Runnable toRun, String comment) {
		executeWaiting(toRun, null, comment, null);
	}

	/**
	 * Runs {@code toRun} on a background thread behind a modal blocking progress
	 * dialog, then returns once the task finishes. Must be called from the FX
	 * thread.
	 * <p>
	 * The dialog has three independently settable areas:
	 * <ul>
	 * <li><b>title</b> — window title bar; set once from this parameter.</li>
	 * <li><b>subtitle</b> — header text inside the dialog; set initially from this
	 * parameter and live-updatable via {@link #setWorkingWheelTitle}.</li>
	 * <li><b>message</b> — text above the progress bar; set initially from this
	 * parameter and live-updatable via {@link #setWorkingWheelMessage}.</li>
	 * </ul>
	 * Progress starts indeterminate and can be updated via
	 * {@link #setWorkingWheelProgress}. All three setters are safe to call from
	 * {@code toRun} (i.e. from the background thread). Any parameter may be
	 * {@code null} to leave that area empty initially.
	 *
	 * @param title    window title bar text
	 * @param subtitle initial dialog header text
	 * @param message  initial message text above the progress bar
	 */
	public static void executeWaiting(Runnable toRun, String title, String subtitle, String message) {
		ProgressTask task = new ProgressTask() {
			{
				if (subtitle != null)
					updateTitle(subtitle);
				if (message != null)
					updateMessage(message);
			}

			@Override
			protected Void call() throws Exception {
				toRun.run();
				return null;
			}
		};
		executeWaiting(task, title);
	}

	/**
	 * Runs a pre-built {@link Task} on a background thread behind a modal blocking
	 * progress dialog, then returns the task's result once it finishes. Must be
	 * called from the FX thread.
	 * <p>
	 * The task drives the dialog directly:
	 * <ul>
	 * <li>{@code task.titleProperty()} — dialog header text; call
	 * {@code updateTitle} to change it live.</li>
	 * <li>{@code task.messageProperty()} — message area above the progress bar;
	 * call {@code updateMessage} from within the task.</li>
	 * <li>{@code task.progressProperty()} — progress bar; call
	 * {@code updateProgress} from within the task (negative value =
	 * indeterminate).</li>
	 * </ul>
	 * <p>
	 * The dialog header is bound to {@code task.titleProperty()}, so
	 * {@code updateTitle()} is reflected immediately whether called from the task
	 * constructor or from within {@link Task#call()}.
	 *
	 * @param windowTitle window title bar text
	 *
	 * @return the value returned by {@link Task#call()}, or {@code null} if the
	 *         task failed or was cancelled
	 */
	public static <T> T executeWaiting(Task<T> task, String windowTitle) {
		ProgressDialog dlg = new ProgressDialog(task);
		dlg.initOwner(mainStage);
		dlg.setTitle(windowTitle);
		dlg.getDialogPane().headerTextProperty().bind(task.titleProperty());
		dlg.getDialogPane().getButtonTypes().clear();
		dlg.setOnCloseRequest(Event::consume);

		Object loopKey = new Object();
		task.setOnSucceeded(e -> Platform.exitNestedEventLoop(loopKey, null));
		task.setOnFailed(e -> {
			log.error("Exception in executeWaiting", task.getException());
			Platform.exitNestedEventLoop(loopKey, null);
		});
		task.setOnCancelled(e -> Platform.exitNestedEventLoop(loopKey, null));

		workingTask = task;
		Thread t = new Thread(task, "executeWaiting");
		t.setDaemon(true);
		t.start();

		dlg.show();
		Platform.enterNestedEventLoop(loopKey);
		// Dialog.hide() silently fails when no button types are registered; go
		// directly to the window to guarantee the dialog closes.
		if (dlg.isShowing())
			dlg.getDialogPane().getScene().getWindow().hide();
		workingTask = null;
		return task.getValue();
	}

	/**
	 * Returns true if any part of rec falls outside all screen bounds.
	 */
	public static boolean isClipped(Rectangle2D rec) {
		double recArea = rec.getWidth() * rec.getHeight();
		if (recArea <= 0)
			return false;
		double visibleArea = 0;
		for (Screen screen : Screen.getScreens()) {
			Rectangle2D bounds = screen.getBounds();
			if (bounds.intersects(rec)) {
				double ix = Math.max(bounds.getMinX(), rec.getMinX());
				double iy = Math.max(bounds.getMinY(), rec.getMinY());
				double ix2 = Math.min(bounds.getMaxX(), rec.getMaxX());
				double iy2 = Math.min(bounds.getMaxY(), rec.getMaxY());
				visibleArea += (ix2 - ix) * (iy2 - iy);
			}
		}
		return visibleArea < recArea;
	}

	/**
	 * Makes the primary stage visible. Used to restore a minimised or hidden
	 * window.
	 */
	public static void openMainWindow() {
		mainStage.show();
	}

	/**
	 * Pushes a context onto the UI stack. Equivalent to
	 * {@link #pushUI(Context, Node) pushUI(ctx, null)}.
	 */
	public static void pushUI(Context ctx) {
		pushUI(ctx, null);
	}

	/**
	 * Pushes a UI component onto the UI stack. Equivalent to
	 * {@link #pushUI(Context, Node) pushUI(null, component)}.
	 */
	public static void pushUI(Node uiComponent) {
		pushUI(null, uiComponent);
	}

	/**
	 * At least one parameter should be specified, the other will be defaulted. When
	 * both are specified, the component is registered in the provided context as a
	 * context GUI component.
	 *
	 * When there is no ctx specified, a context provided by the component will be
	 * used or a default one will be created.
	 *
	 * When there is no component and there is no component registered in context,
	 * no component will be used (only other registered object will be used, e.g.
	 * actions, listeners...).
	 *
	 * @param ctx
	 * @param uiComponent
	 */
	public static void pushUI(Context ctx, Node uiComponent) {
		Node component = null;
		Context lvlCtx = null;
		if (uiComponent == null) {
			if (ctx == null) {
				log.error("No CTX nor Component specified");
				return;
			}
			lvlCtx = ctx;
			ContextSearchResult c = ctx.getValue(CTX_MAIN_COMPONENT);
			if (c == null || !c.isValid())
				log.debug(
						"Pushed context doesn't contain a component to display (key:[{}]) and no component was specified",
						CTX_MAIN_COMPONENT);
			else
				component = (Node) c.getResult();
		} else {
			component = uiComponent;
			if (ctx == null) {
				if (uiComponent instanceof IContextProvider)
					lvlCtx = ((IContextProvider) uiComponent).getItemContext();
				else {
					lvlCtx = new Context("Default context for pushed UI component");
				}
			} else {
				lvlCtx = ctx;
			}

			lvlCtx.put(CTX_MAIN_COMPONENT, uiComponent);
		}

		lvlCtx.setLevelContext();

		try {
			uiContextHolder.push(lvlCtx);
		} catch (Exception e) {
			log.error("Failed to get UI stacked context from switched context PUSH operation.");
		}
		if (component instanceof IStackedComponent) {
			((IStackedComponent) component).afterPush();
		}
	}

	/**
	 * Pops the top context from the UI stack, calling
	 * {@link IStackedComponent#beforePop()} on its main component if applicable.
	 * Returns the popped context, or {@code null} if the operation fails.
	 */
	public static Context popUI() {
		try {
			ContextSearchResult c = uiContextHolder.peek().getValue(CTX_MAIN_COMPONENT);
			if (c.isValid()) {
				Node component = (Node) c.getResult();
				if (component instanceof IStackedComponent) {
					((IStackedComponent) component).beforePop();
				}
			}
			Context ctx = uiContextHolder.pop();
			return ctx;
		} catch (Exception e) {
			log.error("Failed to get UI stacked context from switched context for POP operation.");
		}
		return null;
	}

	public static void setStageIcons(Stage stage, String basePath) {
		int[] sizes = { 16, 22, 24, 32, 48, 64, 128, 256 };
		for (int s : sizes) {
			String path = basePath.contains("${size}") ? basePath.replace("${size}", String.valueOf(s))
					: String.format("%s%d.png", basePath, s);
			Image i = ImageUtils.getImageIfPossible(path, false);
			if (i != null)
				stage.getIcons().add(i);
		}
	}

	@Override
	public String getModuleName() {
		return "BSAppUI";
	}

	@Override
	public String getVersionInfo() {
		return new VersionInfo().getDisplayVersion();
	}
}
