package cz.bliksoft.javautils.app.ui.context;

import java.lang.ref.WeakReference;

import cz.bliksoft.javautils.context.AbstractContextListener;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.context.ContextChangedEvent;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;

/**
 * Whether a key is present in the current context
 * ({@link Context#getCurrentContext()}), as an observable property. Created by
 * {@link ContextBinder#watch(Object)}.
 *
 * <p>
 * The context keeps only a weak reference to the binding: a binding nobody
 * refers to any more (e.g. one of a component that was thrown away) is
 * collected, and its listener leaves the context on the next change. Call
 * {@link #dispose()} to leave at once.
 */
public final class ContextBinding {

	private final Object key;
	private final ReadOnlyBooleanWrapper present = new ReadOnlyBooleanWrapper(false);
	private final Listener listener;

	ContextBinding(Object key) {
		this.key = key;
		this.listener = new Listener(key, this);
		Context.getCurrentContext().addContextListener(listener, true);
	}

	/**
	 * @return the watched key: a {@link Class} (matched by assignability) or any
	 *         other object (by equality)
	 */
	public Object getKey() {
		return key;
	}

	/** @return {@code true} while a value of the key is in the current context */
	public ReadOnlyBooleanProperty present() {
		return present.getReadOnlyProperty();
	}

	/** @return the current value of {@link #present()} */
	public boolean isPresent() {
		return present.get();
	}

	/** Stops watching the context; {@link #present()} keeps its last value. */
	public void dispose() {
		Context.getCurrentContext().removeContextListener(listener);
	}

	private void update(boolean value) {
		// context changes may come from any thread, the property is bound to the UI
		if (Platform.isFxApplicationThread()) {
			present.set(value);
			return;
		}
		try {
			Platform.runLater(() -> present.set(value));
		} catch (IllegalStateException toolkitNotRunning) {
			present.set(value);
		}
	}

	private static final class Listener extends AbstractContextListener<Object> {
		private final WeakReference<ContextBinding> owner;

		Listener(Object key, ContextBinding owner) {
			super(key, "ContextBinding " + key);
			this.owner = new WeakReference<>(owner);
		}

		@Override
		public void fired(ContextChangedEvent<Object> event) {
			ContextBinding binding = owner.get();
			if (binding == null) {
				// the context copies its listener list before notifying, so this is safe
				Context.getCurrentContext().removeContextListener(this);
				return;
			}
			binding.update(event.isNewNotNull());
		}
	}
}
