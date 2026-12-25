package cz.bliksoft.javautils.fx.controls.tabs;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import cz.bliksoft.javautils.app.ui.actions.interfaces.IClose;
import cz.bliksoft.javautils.app.ui.interfaces.IHintProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IIconSpecPropertyProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IStackedComponent;
import cz.bliksoft.javautils.app.ui.interfaces.ITitleProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IVetoClose;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.context.ContextSearchResult;
import cz.bliksoft.javautils.context.IContextProvider;
import cz.bliksoft.javautils.context.holders.SingleContextHolder;
import cz.bliksoft.javautils.fx.tools.ImageUtils;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;

/**
 * A tab pane whose active tab is the current context of its tabs: like
 * {@code BSAppUI.pushUI} for a stack, the values of the selected tab's context
 * are the ones actions and {@code contextVisible} components see.
 * <p>
 * <b>Contexts.</b> The pane's {@link #getItemContext() context} holds, in this
 * order, a {@link SingleContextHolder} with the selected tab's context and the
 * pane's {@link #getOwnContext() own values} (e.g. a workspace's New/Open), so
 * a tab's value wins over the pane's. A tab's context holds its content's
 * context (an {@link IContextProvider} content) or the content itself, then the
 * pane's own values for the tab (its {@link IClose}, see below).
 * <p>
 * <b>Closing</b> follows {@link #closingProperty()}:
 * <ul>
 * <li>{@link TabClosing#DISABLED}: no tab can be closed by the user; code
 * closes them with {@link #closeTab}.</li>
 * <li>{@link TabClosing#ENABLED} (default): per tab. A tab whose context has an
 * {@link IClose} is closable while its {@code getCloseEnabled()} holds; the
 * header's close button calls {@code close()}, and the content closes itself
 * with {@link #closeTab}. A tab without one gets the pane's {@code IClose},
 * which asks the tab's {@link IVetoClose}, if any. Either way the window's
 * Close action (on the current context's {@code IClose}) closes the selected
 * tab as its close button does.</li>
 * <li>{@link TabClosing#FORCED}: every tab is closable and its close button
 * closes it without asking the content.</li>
 * </ul>
 * <b>Header.</b> The title is bound to the content's {@link ITitleProvider}
 * (when {@link #addTab} gets no title), the graphic follows the tab context's
 * {@code ITitleProvider.graphicProperty()} or else its
 * {@link IIconSpecPropertyProvider}, and the tooltip its {@link IHintProvider}.
 * <p>
 * An {@link IStackedComponent} content gets {@code afterPush()} when its tab is
 * added and {@code beforePop()} when it is closed; {@link #setOnClosed}
 * releases closed contents. Tabs added directly to {@link #getTabs()} are
 * handled the same; a tab removed and added back (a reorder) is not closed.
 */
public class ContextTabPane extends TabPane implements IContextProvider {

	/** Who may close tabs, see {@link ContextTabPane}. */
	public enum TabClosing {
		/** Only code closes tabs. */
		DISABLED,
		/** Per tab, by its context's {@code IClose} or {@code IVetoClose}. */
		ENABLED,
		/** Always, without asking the content. */
		FORCED
	}

	private final Context paneContext = new Context("Tab pane");
	private final SingleContextHolder activeHolder = new SingleContextHolder("Selected tab");
	private final Context ownContext = new Context("Tab pane values");
	private final ObjectProperty<TabClosing> closing = new SimpleObjectProperty<>(this, "closing", TabClosing.ENABLED);
	private final Map<Tab, TabState> states = new IdentityHashMap<>();
	private Consumer<Node> onClosed;

	public ContextTabPane() {
		paneContext.addContext(activeHolder);
		paneContext.addContext(ownContext);
		getStyleClass().add("context-tab-pane");
		// tabs close only through requestClose: a closable tab's own removal is vetoed
		setTabClosingPolicy(TabClosingPolicy.ALL_TABS);
		getTabs().addListener((ListChangeListener<Tab>) change -> {
			while (change.next()) {
				for (Tab removed : change.getRemoved())
					removedFromList(removed);
				for (Tab added : change.getAddedSubList())
					install(added);
			}
		});
		getSelectionModel().selectedItemProperty().addListener((obs, was, is) -> activate(is));
		closing.addListener((obs, was, is) -> states.values().forEach(TabState::updateClosable));
	}

	// ---- contexts ----

	/**
	 * The pane's context: the selected tab's context, then the pane's own values.
	 * Push the pane ({@code BSAppUI.pushUI}) or put this context where its tabs'
	 * values should be visible.
	 */
	@Override
	public Context getItemContext() {
		return paneContext;
	}

	/**
	 * The pane's own values, found when the selected tab's context has none of that
	 * key - e.g. a workspace's New/Open/Save All.
	 */
	public Context getOwnContext() {
		return ownContext;
	}

	/** The context of a tab, or {@code null} for a tab not in this pane. */
	public Context contextOf(Tab tab) {
		TabState s = states.get(tab);
		return s != null ? s.context : null;
	}

	private void activate(Tab tab) {
		TabState s = tab != null ? states.get(tab) : null;
		if (s != null) {
			if (activeHolder.getContext() != s.context)
				activeHolder.replaceContext(s.context);
		} else if (activeHolder.isSet()) {
			activeHolder.removeAllContexts();
		}
	}

	// ---- tabs ----

	/**
	 * Adds a tab and selects it.
	 *
	 * @param title   the tab's title; {@code null} binds it to the content's
	 *                {@link ITitleProvider}
	 * @param content the content
	 * @return the new tab
	 */
	public Tab addTab(String title, Node content) {
		Tab tab = new Tab(title, content);
		if (title == null)
			bindTitle(tab, content);
		getTabs().add(tab);
		getSelectionModel().select(tab);
		return tab;
	}

	/** As {@link #addTab(String, Node)}, the title bound to the given value. */
	public Tab addTab(ObservableValue<String> title, Node content) {
		Tab tab = new Tab(null, content);
		tab.textProperty().bind(title);
		getTabs().add(tab);
		getSelectionModel().select(tab);
		return tab;
	}

	private static void bindTitle(Tab tab, Node content) {
		if (content instanceof ITitleProvider tp) {
			if (tp.titleProperty() != null)
				tab.textProperty().bind(tp.titleProperty());
			else if (tp.getTitle() != null)
				tab.setText(tp.getTitle());
		}
	}

	/** The tab of a content, or {@code null}. */
	public Tab tabOf(Node content) {
		for (Tab tab : getTabs())
			if (tab.getContent() == content)
				return tab;
		return null;
	}

	/** Selects the tab of a content; returns whether there is one. */
	public boolean select(Node content) {
		Tab tab = tabOf(content);
		if (tab != null)
			getSelectionModel().select(tab);
		return tab != null;
	}

	/** The contents of the tabs, in tab order. */
	public List<Node> contents() {
		List<Node> result = new ArrayList<>();
		for (Tab tab : getTabs())
			result.add(tab.getContent());
		return result;
	}

	/** The content of the selected tab, or {@code null}. */
	public Node selectedContent() {
		Tab tab = getSelectionModel().getSelectedItem();
		return tab != null ? tab.getContent() : null;
	}

	// ---- closing ----

	public ObjectProperty<TabClosing> closingProperty() {
		return closing;
	}

	public TabClosing getClosing() {
		return closing.get();
	}

	public void setClosing(TabClosing value) {
		closing.set(value == null ? TabClosing.ENABLED : value);
	}

	/** Called with the content of each closed tab, e.g. to dispose it. */
	public void setOnClosed(Consumer<Node> onClosed) {
		this.onClosed = onClosed;
	}

	/**
	 * Closes the tab of a content without asking anyone - what a content's own
	 * {@code IClose.close()} calls once it agreed.
	 *
	 * @return whether there was such a tab
	 */
	public boolean closeTab(Node content) {
		Tab tab = tabOf(content);
		if (tab == null)
			return false;
		closeNow(tab);
		return true;
	}

	/**
	 * Closes a content's tab as its close button would: by the
	 * {@link #closingProperty() policy}, asking the content.
	 *
	 * @return whether the tab is closed
	 */
	public boolean requestClose(Node content) {
		Tab tab = tabOf(content);
		if (tab == null)
			return true;
		requestClose(tab);
		return !getTabs().contains(tab);
	}

	/**
	 * Closes every tab as its close button would, stopping at the first that stays
	 * open.
	 *
	 * @return whether all tabs are closed
	 */
	public boolean closeAll() {
		for (Tab tab : new ArrayList<>(getTabs())) {
			getSelectionModel().select(tab);
			requestClose(tab);
			if (getTabs().contains(tab))
				return false;
		}
		return true;
	}

	private void requestClose(Tab tab) {
		TabState s = states.get(tab);
		if (s == null)
			return;
		switch (getClosing()) {
		case DISABLED -> {
		}
		case FORCED -> closeNow(tab);
		case ENABLED -> {
			IClose close = s.close();
			if (close != null)
				close.close();
		}
		}
	}

	private void closeNow(Tab tab) {
		TabState s = states.get(tab);
		getTabs().remove(tab);
		if (s != null)
			finish(tab, s);
	}

	// ---- tab state ----

	private void install(Tab tab) {
		TabState s = states.get(tab);
		if (s != null) {
			// added back (a reorder): keep it
			s.pendingRemoval = false;
			return;
		}
		s = new TabState(tab);
		states.put(tab, s);
		if (tab.getContent() instanceof IStackedComponent sc)
			sc.afterPush();
		if (tab.isSelected())
			activate(tab);
	}

	/**
	 * A tab left the list: the selection moves on (or empties) right away, but the
	 * tab closes only if it is not added back in the same pulse.
	 */
	private void removedFromList(Tab tab) {
		TabState s = states.get(tab);
		if (s == null)
			return;
		if (activeHolder.getContext() == s.context)
			activate(getSelectionModel().getSelectedItem());
		s.pendingRemoval = true;
		Platform.runLater(() -> {
			if (s.pendingRemoval && !getTabs().contains(tab))
				finish(tab, s);
		});
	}

	private void finish(Tab tab, TabState s) {
		if (states.remove(tab) == null)
			return;
		s.pendingRemoval = false;
		if (activeHolder.getContext() == s.context)
			activate(getSelectionModel().getSelectedItem());
		s.release();
		Node content = tab.getContent();
		if (content instanceof IStackedComponent sc)
			sc.beforePop();
		if (onClosed != null && content != null)
			onClosed.accept(content);
	}

	/** The pane's {@code IClose} of a tab whose content has none. */
	private final class PaneClose implements IClose {
		private final Tab tab;
		private final BooleanProperty enabled = new SimpleBooleanProperty(true);

		PaneClose(Tab tab) {
			this.tab = tab;
			enabled.bind(closing.isNotEqualTo(TabClosing.DISABLED));
		}

		@Override
		public void close() {
			if (getClosing() == TabClosing.DISABLED)
				return;
			if (getClosing() != TabClosing.FORCED) {
				TabState s = states.get(tab);
				IVetoClose veto = s != null ? s.value(IVetoClose.class) : null;
				if (veto != null && !veto.canClose())
					return;
			}
			closeNow(tab);
		}

		@Override
		public BooleanProperty getCloseEnabled() {
			return enabled;
		}
	}

	private final class TabState {
		final Tab tab;
		/**
		 * The tab's context: the content's (or the content), then the pane's values for
		 * the tab.
		 */
		final Context context = new Context("Tab");
		final Context paneValues = new Context("Tab values of the pane");
		final PaneClose paneClose;
		boolean pendingRemoval;
		private BooleanBinding closableBinding;
		private ChangeListener<String> iconListener;
		private ObservableValue<String> iconSpec;

		TabState(Tab tab) {
			this.tab = tab;
			Node content = tab.getContent();
			if (content instanceof IContextProvider cp)
				context.addContext(cp.getItemContext());
			else if (content != null)
				context.addValue(content);
			context.addContext(paneValues);
			paneClose = new PaneClose(tab);
			paneValues.addValue(paneClose);

			tab.setOnCloseRequest(e -> {
				// the pane decides; the tab leaves through closeNow
				e.consume();
				requestClose(tab);
			});
			updateClosable();
			installGraphic();
			installHint();
		}

		<T> T value(Class<T> key) {
			ContextSearchResult r = context.getValue(key);
			return r != null && r.isValid() && key.isInstance(r.getResult()) ? key.cast(r.getResult()) : null;
		}

		/** The tab's {@code IClose}: the content's, else the pane's. */
		IClose close() {
			return value(IClose.class);
		}

		void updateClosable() {
			if (tab.closableProperty().isBound())
				tab.closableProperty().unbind();
			switch (getClosing()) {
			case DISABLED -> tab.setClosable(false);
			case FORCED -> tab.setClosable(true);
			case ENABLED -> {
				IClose c = close();
				BooleanProperty enabled = c != null ? c.getCloseEnabled() : null;
				if (c == null)
					tab.setClosable(false);
				else if (enabled == null)
					tab.setClosable(true);
				else {
					closableBinding = Bindings.createBooleanBinding(enabled::get, enabled);
					tab.closableProperty().bind(closableBinding);
				}
			}
			}
		}

		private void installGraphic() {
			if (tab.getGraphic() != null)
				return;
			ITitleProvider tp = value(ITitleProvider.class);
			if (tp != null && tp.graphicProperty() != null) {
				tab.graphicProperty().bind(tp.graphicProperty());
				return;
			}
			IIconSpecPropertyProvider ip = value(IIconSpecPropertyProvider.class);
			if (ip != null && ip.iconSpecProperty() != null) {
				iconSpec = ip.iconSpecProperty();
				iconListener = (obs, was, is) -> tab.setGraphic(icon(is));
				iconSpec.addListener(iconListener);
				tab.setGraphic(icon(iconSpec.getValue()));
			}
		}

		private static Node icon(String spec) {
			return spec == null || spec.isBlank() ? null : ImageUtils.getIconNode(spec);
		}

		private void installHint() {
			IHintProvider hp = value(IHintProvider.class);
			if (hp == null || hp.hintProperty() == null)
				return;
			ObservableValue<String> hint = hp.hintProperty();
			Tooltip tooltip = new Tooltip();
			tooltip.textProperty().bind(hint);
			tab.tooltipProperty().bind(Bindings.createObjectBinding(
					() -> hint.getValue() == null || hint.getValue().isBlank() ? null : tooltip, hint));
		}

		void release() {
			if (iconSpec != null)
				iconSpec.removeListener(iconListener);
			tab.setOnCloseRequest(null);
			context.removeAllContexts();
		}
	}
}
