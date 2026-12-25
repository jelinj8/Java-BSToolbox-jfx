package cz.bliksoft.javautils.app.ui.builder.loaders.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.ui.interfaces.IMenuItemsProvider;
import cz.bliksoft.javautils.context.Context;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;

/** {@code contextItems}: a menu filled by the current context each time it opens. */
class MenuContextItemsTest {

	@Test
	void theItemsFollowTheCurrentContext() throws Exception {
		try {
			Platform.startup(() -> {
			});
		} catch (IllegalStateException alreadyRunning) {
			// fine
		} catch (UnsupportedOperationException | Error noDisplay) {
			Assumptions.abort("JavaFX cannot start here: " + noDisplay);
		}
		CompletableFuture<Void> done = new CompletableFuture<>();
		Platform.runLater(() -> {
			Context previous = Context.getCurrentContext().getContext();
			try {
				Context root = new Context("root");
				Context.setCurrentContext(root);
				Menu menu = new Menu("Debug");
				MenuFileLoader.contextItems(menu, "debug", "(none)");
				MenuItem own = new MenuItem("Attach");
				menu.getItems().add(own);

				open(menu);
				assertEquals(List.of("Attach", "(none)"), texts(menu));
				assertTrue(menu.getItems().get(1).isDisable());

				Context tab = new Context("tab");
				IMenuItemsProvider provider = key -> "debug".equals(key)
						? List.of(new MenuItem("Start recording"), new MenuItem("Replay"))
						: null;
				tab.addValue(provider);
				root.addContext(tab);
				open(menu);
				assertEquals(List.of("Attach", "Start recording", "Replay"), texts(menu));
				open(menu);
				assertEquals(List.of("Attach", "Start recording", "Replay"), texts(menu), "replaced, not added");

				root.removeContext(tab);
				open(menu);
				assertEquals(List.of("Attach", "(none)"), texts(menu));
				done.complete(null);
			} catch (Throwable e) {
				done.completeExceptionally(e);
			} finally {
				if (previous != null)
					Context.setCurrentContext(previous);
				else
					Context.getCurrentContext().removeAllContexts();
			}
		});
		done.get(20, TimeUnit.SECONDS);
	}

	private static void open(Menu menu) {
		Event.fireEvent(menu, new Event(Menu.ON_SHOWING));
	}

	private static List<String> texts(Menu menu) {
		return menu.getItems().stream().map(MenuItem::getText).toList();
	}
}
