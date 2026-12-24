package cz.bliksoft.javautils.app.ui.actions.basic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.permissions.DefaultAllmightyUserInfo;
import cz.bliksoft.javautils.app.permissions.UserInfo;
import cz.bliksoft.javautils.app.ui.administration.AdministrationPanel;
import cz.bliksoft.javautils.context.Context;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanWrapper;

class OpenAdministrationActionTest {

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

	private static void setOpen(boolean open) throws ReflectiveOperationException {
		Field f = AdministrationPanel.class.getDeclaredField("open");
		f.setAccessible(true);
		((ReadOnlyBooleanWrapper) f.get(null)).set(open);
	}

	/** The administration cannot be stacked on itself. */
	@Test
	void hiddenWhileTheAdministrationIsOpen() throws Exception {
		AtomicReference<Throwable> error = new AtomicReference<>();
		CountDownLatch done = new CountDownLatch(1);
		Platform.runLater(() -> {
			try {
				Context ctx = new Context("admin test");
				Context.setCurrentContext(ctx);
				OpenAdministrationAction action = new OpenAdministrationAction();
				assertFalse(action.visibleProperty().get(), "no user");

				ctx.put(UserInfo.class, new DefaultAllmightyUserInfo());
				assertTrue(action.visibleProperty().get(), "a user, administration closed");

				// the panel itself needs a whole app (settings, filesystem): only its open flag,
				// which afterPush/beforePop set
				setOpen(true);
				assertFalse(action.visibleProperty().get(), "administration open");
				setOpen(false);
				assertTrue(action.visibleProperty().get(), "administration closed again");
			} catch (Throwable t) {
				error.set(t);
			} finally {
				Context.setCurrentContext(new Context("empty"));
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
