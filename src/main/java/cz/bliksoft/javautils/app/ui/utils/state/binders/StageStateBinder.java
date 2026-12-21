package cz.bliksoft.javautils.app.ui.utils.state.binders;

import javafx.application.Platform;
import javafx.geometry.Dimension2D;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

import cz.bliksoft.javautils.app.BSAppJFX;
import cz.bliksoft.javautils.app.ui.BSAppUI;

public final class StageStateBinder {

	private StageStateBinder() {
	}

	/**
	 * Uloží stav okna (on-demand). Klíče: ${pfx}.x .y .w .h .max .fs
	 *
	 * Doporučený prefix: windowKey + ".@stage"
	 */
	public static void save(Stage stage, String pfx) {
		Objects.requireNonNull(stage, "stage");
		Objects.requireNonNull(pfx, "pfx");

		BSAppJFX.getLocalProperties().putBool(pfx + ".max", stage.isMaximized());
		BSAppJFX.getLocalProperties().putBool(pfx + ".fs", stage.isFullScreen());

		// content size as it is now (also maximized/full screen): a scene created
		// with it gets its first layout at the size the window will have
		Scene scene = stage.getScene();
		if (scene != null && scene.getWidth() > 0 && scene.getHeight() > 0) {
			BSAppJFX.getLocalProperties().putDouble(pfx + ".sw", scene.getWidth());
			BSAppJFX.getLocalProperties().putDouble(pfx + ".sh", scene.getHeight());
		}

		// Ulož "normal bounds" pouze pokud okno není max/fullscreen
		if (!stage.isMaximized() && !stage.isFullScreen()) {
			double x = stage.getX();
			double y = stage.getY();
			double w = stage.getWidth();
			double h = stage.getHeight();

			if (Double.isFinite(x) && Double.isFinite(y)) {
				BSAppJFX.getLocalProperties().putDouble(pfx + ".x", x);
				BSAppJFX.getLocalProperties().putDouble(pfx + ".y", y);
			}
			if (Double.isFinite(w) && Double.isFinite(h) && w > 200 && h > 150) {
				BSAppJFX.getLocalProperties().putDouble(pfx + ".w", w);
				BSAppJFX.getLocalProperties().putDouble(pfx + ".h", h);
			}
		}
	}

	/**
	 * The content (scene) size saved by {@link #save(Stage, String)}, or
	 * {@code null}. Create the window's scene with it
	 * ({@code new Scene(root, w, h)}): JavaFX lays the scene out at its own size
	 * when the window is shown, before the stage size applies, so a scene
	 * created at its preferred size is laid out twice and split panes lose
	 * their proportions.
	 */
	public static Dimension2D savedSceneSize(String pfx) {
		Double w = BSAppJFX.getLocalProperties().getDouble(pfx + ".sw");
		Double h = BSAppJFX.getLocalProperties().getDouble(pfx + ".sh");
		if (w == null || h == null || !Double.isFinite(w) || !Double.isFinite(h) || w <= 0 || h <= 0)
			return null;
		return new Dimension2D(w, h);
	}

	/**
	 * Obnoví stav okna (on-demand). Volat po vytvoření scény; bezpečné je zavolat
	 * před show(), protože aplikace proběhne přes Platform.runLater(). For
	 * dialogs, which size themselves after onShowing. A window shown by the
	 * caller should use {@link #restoreNow(Stage, String)} before show().
	 */
	public static void restore(Stage stage, String pfx) {
		Objects.requireNonNull(stage, "stage");
		Objects.requireNonNull(pfx, "pfx");

		Platform.runLater(() -> restoreNow(stage, pfx));
	}

	/**
	 * Restores the window state immediately: before show() the stage opens at
	 * the saved bounds (maximized / full screen applied at show), so its content
	 * is laid out once, at its final size, when the scene was created with
	 * {@link #savedSceneSize(String)}.
	 */
	public static void restoreNow(Stage stage, String pfx) {
		Objects.requireNonNull(stage, "stage");
		Objects.requireNonNull(pfx, "pfx");

		Double w = BSAppJFX.getLocalProperties().getDouble(pfx + ".w");
		Double h = BSAppJFX.getLocalProperties().getDouble(pfx + ".h");
		Double x = BSAppJFX.getLocalProperties().getDouble(pfx + ".x");
		Double y = BSAppJFX.getLocalProperties().getDouble(pfx + ".y");
		Boolean max = BSAppJFX.getLocalProperties().getBool(pfx + ".max");
		Boolean fs = BSAppJFX.getLocalProperties().getBool(pfx + ".fs");

		// Nejprve velikost/pozice (normal bounds)
		if (w != null && h != null && Double.isFinite(w) && Double.isFinite(h) && w > 200 && h > 150) {
			stage.setWidth(w);
			stage.setHeight(h);
		}
		if (x != null && y != null && Double.isFinite(x) && Double.isFinite(y)) {
			stage.setX(x);
			stage.setY(y);
		}

		// Přesuň/zmenši okno do viditelné oblasti; maximalizovaná/fullscreen
		// okna řeší platforma sama a jejich "normal bounds" se nemají měnit
		boolean maximizing = Boolean.TRUE.equals(max) || Boolean.TRUE.equals(fs);
		if (!maximizing)
			BSAppUI.fitToScreen(stage);

		// Pak stavy
		if (fs != null)
			stage.setFullScreen(fs);
		if (max != null)
			stage.setMaximized(max);
	}
}
