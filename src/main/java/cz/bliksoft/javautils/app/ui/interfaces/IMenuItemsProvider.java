package cz.bliksoft.javautils.app.ui.interfaces;

import java.util.List;

import javafx.scene.control.MenuItem;

/**
 * Gives the items of a menu built with {@code contextItems="<key>"}, for the
 * value in the current context: each time the menu opens, its items of the last
 * opening are replaced by the provider's ({@code MenuFileLoader}). For items
 * that depend on the state of the current component, such as a debug tools menu
 * of the selected editor.
 */
public interface IMenuItemsProvider {

	/**
	 * @param key the menu's {@code contextItems}
	 * @return new items for the menu, {@code null} or empty for none; called on the
	 *         FX thread each time the menu opens
	 */
	List<MenuItem> menuItems(String key);
}
