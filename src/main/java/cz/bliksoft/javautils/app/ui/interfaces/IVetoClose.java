package cz.bliksoft.javautils.app.ui.interfaces;

/**
 * Implemented by a component that may refuse to be closed, e.g. one with
 * unsaved changes asking "save / discard / cancel". A host that closes the
 * component itself - such as {@code ContextTabPane} for a tab without its own
 * {@code IClose} - asks it first.
 */
public interface IVetoClose {

	/**
	 * Called before the component is closed; may ask the user.
	 *
	 * @return {@code false} to keep it open
	 */
	boolean canClose();
}
