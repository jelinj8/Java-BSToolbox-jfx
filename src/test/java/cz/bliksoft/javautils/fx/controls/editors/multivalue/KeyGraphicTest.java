package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.fx.FxTestToolkit;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;

/** {@link KeyValueEditor#setKeyGraphic} and its tooltip: what a key cell shows after its key. */
class KeyGraphicTest {

	@BeforeAll
	static void startFx() throws Exception {
		FxTestToolkit.start();
	}

	@Test
	void theKeysShowTheirGraphic() throws Exception {
		CompletableFuture<List<String>> shown = new CompletableFuture<>();
		Platform.runLater(() -> {
			try {
				KeyValueEditor<String> editor = new KeyValueEditor<>();
				Map<String, String> data = new LinkedHashMap<>();
				data.put("plain", "1");
				data.put("marked", "2");
				editor.loadFrom(data);
				editor.setKeyTooltip(key -> key.equals("marked") ? "what it is" : null);
				editor.setKeyGraphic(key -> key.equals("marked") ? new Label("badge") : null);
				new Scene(editor, 400, 300);
				editor.applyCss();
				editor.layout();
				shown.complete(editor.lookupAll(".table-cell").stream().filter(KeyTableCell.class::isInstance)
						.map(KeyTableCell.class::cast).filter(c -> !c.isEmpty())
						.map(c -> c.getText() + (c.getGraphic() instanceof Label l ? " [" + l.getText() + "]" : "")
								+ (c.getTooltip() != null ? " " + c.getTooltip().getText() : ""))
						.sorted().toList());
			} catch (Throwable e) {
				shown.completeExceptionally(e);
			}
		});
		assertEquals(List.of("marked [badge] what it is", "plain"), shown.get(20, TimeUnit.SECONDS));
	}
}
