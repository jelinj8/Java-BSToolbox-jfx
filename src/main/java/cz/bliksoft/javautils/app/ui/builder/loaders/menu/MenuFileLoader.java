package cz.bliksoft.javautils.app.ui.builder.loaders.menu;

import java.util.ArrayList;
import java.util.List;

import cz.bliksoft.javautils.app.ui.actions.ActionBinder;
import cz.bliksoft.javautils.app.ui.interfaces.IMenuItemsProvider;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.context.ContextSearchResult;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;

/**
 * {@code type="Menu"}: attributes {@code text}, {@code mnemonic},
 * {@code disable}. With {@code contextItems="<key>"} the items of the current
 * context's {@link IMenuItemsProvider} for the key follow the menu's own items,
 * asked each time the menu opens; {@code emptyText} (default "(none)") is shown,
 * disabled, while there are none.
 */
public class MenuFileLoader extends FileLoader {

	private static final String DYNAMIC = MenuFileLoader.class.getName() + ".dynamic";

	@Override
	public Object loadObject(FileObject file) {
		Menu m = new Menu();
		m.setText(ActionBinder.withMnemonic(file.getLocalizedAttribute("text", file.getName()),
				file.getLocalizedAttribute("mnemonic", null)));
		m.setDisable(file.getBool("disable", false));
		String key = file.getAttribute("contextItems", null);
		if (key != null && !key.isBlank())
			contextItems(m, key.trim(), file.getLocalizedAttribute("emptyText", "(none)"));
		return m;
	}

	/**
	 * Fills the menu from the current context's {@link IMenuItemsProvider} each
	 * time it opens; usable from code.
	 */
	public static void contextItems(Menu menu, String key, String emptyText) {
		MenuItem empty = new MenuItem(emptyText);
		empty.setDisable(true);
		// a menu without items does not open
		menu.getItems().add(empty);
		List<MenuItem> added = new ArrayList<>();
		menu.getProperties().put(DYNAMIC, added);
		menu.addEventHandler(Menu.ON_SHOWING, e -> refresh(menu, key, empty, added));
	}

	private static void refresh(Menu menu, String key, MenuItem empty, List<MenuItem> added) {
		menu.getItems().removeAll(added);
		menu.getItems().remove(empty);
		added.clear();
		ContextSearchResult found = Context.getCurrentContext().getValue(IMenuItemsProvider.class);
		List<MenuItem> items = found != null && found.isValid() && found.getResult() instanceof IMenuItemsProvider p
				? p.menuItems(key)
				: null;
		if (items != null)
			added.addAll(items);
		menu.getItems().addAll(added.isEmpty() ? List.of(empty) : added);
	}

	@Override
	public String getSupportedType() {
		return "Menu";
	}
}
