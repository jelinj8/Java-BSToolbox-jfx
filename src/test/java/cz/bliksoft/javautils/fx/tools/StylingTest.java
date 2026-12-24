package cz.bliksoft.javautils.fx.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

class StylingTest {

	@BeforeAll
	static void startFx() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		try {
			Platform.startup(started::countDown);
		} catch (IllegalStateException alreadyRunning) {
			started.countDown();
		} catch (UnsupportedOperationException | Error noDisplay) {
			Assumptions.abort("JavaFX cannot start here: " + noDisplay);
		}
		assertTrue(started.await(10, TimeUnit.SECONDS));
		Platform.setImplicitExit(false);
	}

	/** A stage shown with a splash scene and then given its real scene. */
	@Test
	void aSceneSetOnAShownWindowIsStyled() throws Exception {
		AtomicReference<Throwable> error = new AtomicReference<>();
		CountDownLatch done = new CountDownLatch(1);
		Platform.runLater(() -> {
			Stage stage = new Stage();
			try {
				Styling.setThemeMode(Styling.ThemeMode.DARK);
				Styling.installGlobalCss();
				Scene splash = new Scene(new StackPane(), 100, 100);
				stage.setScene(splash);
				stage.show();
				assertFalse(splash.getStylesheets().isEmpty(), "the splash scene is styled");

				Scene real = new Scene(new StackPane(), 100, 100);
				stage.setScene(real);
				assertTrue(real.getStylesheets().stream().anyMatch(s -> s.endsWith("/css/app-ui-themed.css")),
						"the later scene is styled: " + real.getStylesheets());
				assertTrue(real.getRoot().getPseudoClassStates().stream().anyMatch(p -> "dark".equals(p.getPseudoClassName())),
						"the later scene gets the theme");
			} catch (Throwable t) {
				error.set(t);
			} finally {
				stage.hide();
				done.countDown();
			}
		});
		assertTrue(done.await(10, TimeUnit.SECONDS));
		if (error.get() instanceof Error e)
			throw e;
		if (error.get() instanceof Exception e)
			throw e;
	}
}
