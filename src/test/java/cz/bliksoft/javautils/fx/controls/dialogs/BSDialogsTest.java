package cz.bliksoft.javautils.fx.controls.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.fx.customization.BSButtonTypes;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;
import javafx.stage.Window;

class BSDialogsTest {

	private static boolean fxStarted;

	@BeforeAll
	static void startFx() {
		try {
			Platform.startup(() -> {
			});
			fxStarted = true;
		} catch (IllegalStateException alreadyStarted) {
			fxStarted = true;
		} catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
			fxStarted = false;
		}
	}

	@Test
	void stockButtonsAreTranslatedAndOthersKept() {
		assertSame(BSButtonTypes.OK, BSButtonTypes.translated(ButtonType.OK));
		assertSame(BSButtonTypes.CANCEL, BSButtonTypes.translated(ButtonType.CANCEL));
		assertSame(BSButtonTypes.CLOSE, BSButtonTypes.translated(ButtonType.CLOSE));
		assertSame(BSButtonTypes.SAVE, BSButtonTypes.translated(BSButtonTypes.SAVE));
	}

	@Test
	void aPreparedDialogIsOwnedAndHasTheTranslatedButtons() throws Exception {
		assumeTrue(fxStarted, "no display");
		fx(() -> {
			Stage owner = new Stage();
			owner.setScene(new javafx.scene.Scene(new javafx.scene.layout.Pane()));
			TextInputDialog input = BSDialogs.prepare(new TextInputDialog(), owner);
			assertSame(owner, input.getOwner());
			assertEquals(List.of(BSButtonTypes.OK, BSButtonTypes.CANCEL), input.getDialogPane().getButtonTypes());

			Alert alert = BSDialogs.alert(Alert.AlertType.CONFIRMATION, "sure?", owner);
			assertSame(owner, alert.getOwner());
			assertEquals(List.of(BSButtonTypes.OK, BSButtonTypes.CANCEL), alert.getDialogPane().getButtonTypes());
			assertEquals(null, alert.getHeaderText());

			Window known = BSDialogs.owner((Window) owner);
			assertSame(owner, known);


			Alert stock = new Alert(Alert.AlertType.INFORMATION);
			BSButtonTypes.localizeAlert(stock);
			assertEquals(List.of(BSButtonTypes.OK), stock.getDialogPane().getButtonTypes());
			return null;
		});
	}

	private static <T> T fx(Callable<T> action) throws Exception {
		CompletableFuture<T> result = new CompletableFuture<>();
		Platform.runLater(() -> {
			try {
				result.complete(action.call());
			} catch (Throwable e) {
				result.completeExceptionally(e);
			}
		});
		try {
			return result.get(10, TimeUnit.SECONDS);
		} catch (java.util.concurrent.ExecutionException e) {
			if (e.getCause() instanceof Exception ex)
				throw ex;
			throw new AssertionError(e.getCause());
		}
	}
}
