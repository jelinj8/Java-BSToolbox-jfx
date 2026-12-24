package cz.bliksoft.javautils.app.ui.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.ui.builder.UIComposer;
import cz.bliksoft.javautils.context.Context;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.Button;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.Region;

class ContextBinderTest {

	interface Editor {
	}

	static class EditorImpl implements Editor {
	}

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
	}

	@AfterEach
	void clearContext() throws Exception {
		onFx(() -> Context.setCurrentContext(new Context("empty")));
	}

	/** Runs on the FX thread, so context changes reach the bindings at once. */
	private static void onFx(ThrowingRunnable r) throws Exception {
		AtomicReference<Throwable> error = new AtomicReference<>();
		CountDownLatch done = new CountDownLatch(1);
		Platform.runLater(() -> {
			try {
				r.run();
			} catch (Throwable t) {
				error.set(t);
			} finally {
				done.countDown();
			}
		});
		assertTrue(done.await(10, TimeUnit.SECONDS));
		if (error.get() instanceof Exception e)
			throw e;
		if (error.get() instanceof Error e)
			throw e;
	}

	interface ThrowingRunnable {
		void run() throws Exception;
	}

	@Test
	void presenceFollowsAValueOfTheKeyClassInTheCurrentContext() throws Exception {
		onFx(() -> {
			Context ctx = new Context("editor window");
			Context.setCurrentContext(ctx);
			ContextBinding b = ContextBinder.watch(Editor.class);
			assertFalse(b.isPresent());

			EditorImpl editor = new EditorImpl();
			ctx.addValue(editor);
			assertTrue(b.isPresent(), "a value assignable to the key class");

			ctx.removeValue(editor);
			assertFalse(b.isPresent());
			b.dispose();
		});
	}

	@Test
	void switchingTheCurrentContextShowsAndHidesTheNode() throws Exception {
		onFx(() -> {
			Context editorCtx = new Context("editor");
			editorCtx.addValue(new EditorImpl());
			Context mainCtx = new Context("main");
			Context.setCurrentContext(mainCtx);

			ToolBar debug = new ToolBar(new Button("run"));
			ContextBinder.bindVisible(debug, Editor.class);
			assertFalse(debug.isVisible());
			assertFalse(debug.isManaged(), "a hidden toolbar takes no space");

			Context.setCurrentContext(editorCtx);
			assertTrue(debug.isVisible());
			assertTrue(debug.isManaged());

			Context.setCurrentContext(mainCtx);
			assertFalse(debug.isVisible());
		});
	}

	@Test
	void enabledAndMenuItems() throws Exception {
		onFx(() -> {
			Context ctx = new Context("w");
			Context.setCurrentContext(ctx);
			MenuItem item = new MenuItem("step");
			Button btn = new Button("x");
			ContextBinder.bindVisible(item, Editor.class);
			ContextBinder.bindEnabled(btn, Editor.class);
			assertFalse(item.isVisible());
			assertTrue(btn.isDisable());

			ctx.addValue(new EditorImpl());
			assertTrue(item.isVisible());
			assertFalse(btn.isDisable());
		});
	}

	@Test
	void conditionsAddUp() throws Exception {
		onFx(() -> {
			Context ctx = new Context("w");
			Context.setCurrentContext(ctx);
			Button btn = new Button("run");
			SimpleBooleanProperty actionVisible = new SimpleBooleanProperty(true);
			VisibilityConditions.add(btn, actionVisible);
			ContextBinder.bindVisible(btn, Editor.class);
			assertEquals(2, VisibilityConditions.of(btn).size());
			assertFalse(btn.isVisible(), "the context condition is not met");

			ctx.addValue(new EditorImpl());
			assertTrue(btn.isVisible());

			actionVisible.set(false);
			assertFalse(btn.isVisible(), "the action condition is not met");
		});
	}

	@Test
	void toolBarHidesWhenAllItsItemsAreHidden() throws Exception {
		onFx(() -> {
			SimpleBooleanProperty a = new SimpleBooleanProperty(true);
			SimpleBooleanProperty b = new SimpleBooleanProperty(false);
			Button ba = new Button("a");
			Button bb = new Button("b");
			VisibilityConditions.add(ba, a);
			VisibilityConditions.add(bb, b);
			ToolBar tb = new ToolBar(ba, new Separator(), bb, new Region());
			UIComposer.bindToolBarVisibility(tb);
			assertTrue(tb.isVisible());

			a.set(false);
			assertFalse(tb.isVisible(), "separators and empty spacers do not count");
			assertFalse(tb.isManaged());

			b.set(true);
			assertTrue(tb.isVisible());

			b.set(false);
			Button added = new Button("added later");
			tb.getItems().add(added);
			assertTrue(tb.isVisible(), "items added later count");
			tb.getItems().remove(added);
			assertFalse(tb.isVisible());
		});
	}

	@Test
	void keysFromDefinitions() {
		assertSame(Editor.class, ContextBinder.resolveKey(" " + Editor.class.getName() + " "));
		assertEquals("someKey", ContextBinder.resolveKey("someKey"));
	}
}
