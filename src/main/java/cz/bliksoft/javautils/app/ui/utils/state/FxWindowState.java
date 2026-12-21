package cz.bliksoft.javautils.app.ui.utils.state;

import javafx.geometry.Dimension2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

import cz.bliksoft.javautils.app.ui.utils.state.binders.StageStateBinder;

public final class FxWindowState {

	private FxWindowState() {
	}

	/**
	 * Creates the window's scene at its saved content size, else at the given
	 * default size, so its first layout happens at the size the restored window
	 * will have. Pair with {@link #restoreWindow(Stage, Node, String)} before
	 * show().
	 */
	public static Scene createScene(Parent root, String windowKey, double defaultWidth, double defaultHeight) {
		Dimension2D size = StageStateBinder.savedSceneSize(windowKey + ".@stage");
		return size != null ? new Scene(root, size.getWidth(), size.getHeight())
				: new Scene(root, defaultWidth, defaultHeight);
	}

	/**
	 * Obnoví Stage + uložené komponenty v podstromu. Call before show(): the
	 * stage bounds are applied immediately.
	 */
	public static void restoreWindow(Stage stage, Node root, String windowKey) {
		Objects.requireNonNull(stage);
		Objects.requireNonNull(root);
		Objects.requireNonNull(windowKey);

		// 1) Stage
		StageStateBinder.restoreNow(stage, windowKey + ".@stage");

		// 2) Podstrom (dědičný ctx/key uvnitř rootu)
		FxStateManager sm = new FxStateManager(windowKey);
		sm.restoreState(root);
	}

	/**
	 * Uloží Stage + stav komponent v podstromu (on-demand, typicky při zavření
	 * okna).
	 */
	public static void persistWindow(Stage stage, Node root, String windowKey) {
		Objects.requireNonNull(stage);
		Objects.requireNonNull(root);
		Objects.requireNonNull(windowKey);

		// 1) Podstrom
		FxStateManager sm = new FxStateManager(windowKey);
		sm.persistState(root);

		// 2) Stage
		StageStateBinder.save(stage, windowKey + ".@stage");
	}
}
