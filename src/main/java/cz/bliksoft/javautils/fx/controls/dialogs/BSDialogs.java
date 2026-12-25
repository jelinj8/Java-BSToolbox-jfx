package cz.bliksoft.javautils.fx.controls.dialogs;

import cz.bliksoft.javautils.app.ui.BSAppUI;
import cz.bliksoft.javautils.fx.customization.BSButtonTypes;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Dialogs of an application: owned by the window they are opened from (so
 * they stay on top of it, are modal to it and take its icon and stylesheets)
 * and with the localized buttons of {@link BSButtonTypes}.
 *
 * <p>
 * A standard {@link ButtonType} (OK, CANCEL, YES, NO, CLOSE, ...) of a prepared
 * dialog is replaced by its localized equivalent, so compare the result with
 * the {@code BSButtonTypes} constants, not with {@code ButtonType}.
 *
 * <pre>
 * TextInputDialog input = BSDialogs.prepare(new TextInputDialog(), this);
 * Alert confirm = BSDialogs.alert(AlertType.CONFIRMATION, "Remove it?", this);
 * if (confirm.showAndWait().orElse(BSButtonTypes.CANCEL) == BSButtonTypes.OK) ...
 * </pre>
 *
 * The owner chain is the one of {@link BSAppUI#getDialogOwner(Window)}, with
 * the focused stage of the application before the main stage, so a dialog
 * opened without a known window (from a static helper) belongs to the window
 * the user works in.
 */
public final class BSDialogs {

	private BSDialogs() {
	}

	/**
	 * @param from the node opening the dialog, may be {@code null}
	 * @return the stage of the node, else the focused stage of the application,
	 *         else the main stage; {@code null} only without any of them
	 */
	public static Window owner(Node from) {
		return owner(from != null && from.getScene() != null ? from.getScene().getWindow() : null);
	}

	/**
	 * @param known a known owner, may be {@code null} or a popup (a context menu,
	 *              a combo box list)
	 * @return the stage of {@code known} (a popup's owner stage), else the
	 *         focused stage of the application, else the main stage
	 */
	public static Window owner(Window known) {
		Window w = known;
		while (w instanceof PopupWindow popup)
			w = popup.getOwnerWindow();
		if (w != null)
			return w;
		for (Window open : Window.getWindows()) {
			if (open instanceof Stage && open.isShowing() && open.isFocused())
				return open;
		}
		return BSAppUI.getDialogOwner((Window) null);
	}

	/** {@link #prepare(Dialog, Window)} with the owner of {@code from}. */
	public static <D extends Dialog<?>> D prepare(D dialog, Node from) {
		return prepare(dialog, owner(from));
	}

	/**
	 * Gives a not yet shown dialog without an owner its owner
	 * ({@link #owner(Window)}) and localizes its standard buttons. Call it after
	 * the buttons are added.
	 *
	 * @return {@code dialog}
	 */
	public static <D extends Dialog<?>> D prepare(D dialog, Window owner) {
		Window resolved = owner(owner);
		if (resolved != null && dialog.getOwner() == null && !dialog.isShowing()) {
			try {
				dialog.initOwner(resolved);
			} catch (IllegalStateException e) {
				// shown before: the owner can no longer be set
			}
		}
		BSButtonTypes.localize(dialog.getDialogPane());
		return dialog;
	}

	/**
	 * An alert owned by the window of {@code from}, with localized buttons and no
	 * header; no {@code buttons} = the default ones of the type.
	 */
	public static Alert alert(Alert.AlertType type, String text, Node from, ButtonType... buttons) {
		return alert(type, text, owner(from), buttons);
	}

	/**
	 * An alert owned by {@code owner} ({@link #owner(Window)}), with localized
	 * buttons and no header; no {@code buttons} = the default ones of the type.
	 */
	public static Alert alert(Alert.AlertType type, String text, Window owner, ButtonType... buttons) {
		Alert alert = new Alert(type, text, buttons);
		alert.setHeaderText(null);
		return prepare(alert, owner);
	}
}
