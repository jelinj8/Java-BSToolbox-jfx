package cz.bliksoft.javautils.fx;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;

import javafx.application.Platform;

/**
 * Starts the JavaFX toolkit once per test JVM. Where it cannot start (no display, no
 * native libraries, as on a CI runner) every test that needs it is skipped: after a
 * failed start JavaFX counts as started, so a second {@code Platform.startup} would
 * not fail but leave the tests waiting for a toolkit that never runs.
 */
public final class FxTestToolkit {

	private static Boolean started;
	private static String failure;

	private FxTestToolkit() {
	}

	/** Starts the toolkit, or skips the calling test when it cannot start. */
	public static void start() {
		Assumptions.assumeTrue(available(), () -> "JavaFX cannot start here: " + failure);
	}

	/** @return whether the toolkit runs; starts it at the first call */
	public static synchronized boolean available() {
		if (started == null) {
			CountDownLatch running = new CountDownLatch(1);
			try {
				Platform.startup(running::countDown);
				started = running.await(10, TimeUnit.SECONDS);
				if (!started)
					failure = "the toolkit did not start in 10 s";
			} catch (IllegalStateException alreadyRunning) {
				started = true; // started by other code of this JVM
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				started = false;
				failure = e.toString();
			} catch (RuntimeException | Error e) {
				started = false;
				failure = e.toString();
			}
		}
		return started;
	}
}
