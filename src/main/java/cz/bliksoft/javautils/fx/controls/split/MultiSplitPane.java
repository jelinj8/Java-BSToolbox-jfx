package cz.bliksoft.javautils.fx.controls.split;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import cz.bliksoft.javautils.fx.controls.split.SplitSlot.Mode;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

/**
 * A split pane whose items are sized by {@link SplitSlot}s: sidebars in pixels,
 * the others by a share of the rest or taking what is left. Every layout pass
 * computes the lengths from the slot values ({@link SplitLayout}), so pixel
 * slots keep their length whatever size the pane gets, and when it gets it.
 * <p>
 * Dragging a divider changes the values of the slots on both sides. A
 * double-click on a divider hides a collapsible neighbour and shows it again.
 * <p>
 * It carries the style classes of {@code SplitPane} ({@code split-pane},
 * {@code split-pane-divider} and the pseudo-classes {@code horizontal} and
 * {@code vertical}) to look the same, plus {@code multi-split-pane} and
 * {@code multi-split-pane-divider}. Its state is saved by
 * {@code MultiSplitPaneBinder}.
 */
public class MultiSplitPane extends Region {

	private static final PseudoClass HORIZONTAL = PseudoClass.getPseudoClass("horizontal");
	private static final PseudoClass VERTICAL = PseudoClass.getPseudoClass("vertical");
	private static final double DEFAULT_DIVIDER = 5;

	private final List<Node> items = new ArrayList<>();
	private final List<SplitSlot> slots = new ArrayList<>();
	private final List<Region> dividers = new ArrayList<>();

	private double[] lastSizes = new double[0];
	private double[] lastMins = new double[0];
	private double lastAvailable;

	private double dragStart;
	private double[] dragSizes;

	private final ObjectProperty<Orientation> orientation = new SimpleObjectProperty<>(this, "orientation",
			Orientation.HORIZONTAL) {
		@Override
		protected void invalidated() {
			updateOrientation();
			requestLayout();
		}
	};

	public MultiSplitPane() {
		this(Orientation.HORIZONTAL);
	}

	public MultiSplitPane(Orientation orientation) {
		getStyleClass().addAll("split-pane", "multi-split-pane");
		Rectangle clip = new Rectangle();
		clip.widthProperty().bind(widthProperty());
		clip.heightProperty().bind(heightProperty());
		setClip(clip);
		this.orientation.set(orientation);
		updateOrientation();
	}

	public ObjectProperty<Orientation> orientationProperty() {
		return orientation;
	}

	public Orientation getOrientation() {
		return orientation.get();
	}

	public void setOrientation(Orientation o) {
		orientation.set(o);
	}

	/** Adds an item at the end. */
	public MultiSplitPane add(Node content, SplitSlot slot) {
		items.add(content);
		slots.add(slot);
		slot.valueProperty().addListener(o -> requestLayout());
		slot.collapsedProperty().addListener(o -> requestLayout());
		if (items.size() > 1)
			dividers.add(createDivider(dividers.size()));
		List<Node> children = new ArrayList<>(items);
		children.addAll(dividers);
		getChildren().setAll(children);
		return this;
	}

	public List<Node> getItems() {
		return Collections.unmodifiableList(items);
	}

	public List<SplitSlot> getSlots() {
		return Collections.unmodifiableList(slots);
	}

	public SplitSlot getSlot(Node content) {
		int i = items.indexOf(content);
		return i < 0 ? null : slots.get(i);
	}

	/** The current lengths of the items (from the last layout). */
	public double[] getSizes() {
		return lastSizes.clone();
	}

	/**
	 * Hides or shows a neighbour of divider {@code index}: a hidden one is shown;
	 * otherwise a collapsible neighbour that is no rest slot is hidden, the one
	 * before the divider first.
	 */
	public void toggleCollapse(int index) {
		SplitSlot a = slots.get(index);
		SplitSlot b = slots.get(index + 1);
		if (a.isCollapsed()) {
			a.setCollapsed(false);
			return;
		}
		if (b.isCollapsed()) {
			b.setCollapsed(false);
			return;
		}
		for (SplitSlot s : new SplitSlot[] { a, b })
			if (s.isCollapsible() && s.getMode() != Mode.REST) {
				s.setCollapsed(true);
				return;
			}
		for (SplitSlot s : new SplitSlot[] { a, b })
			if (s.isCollapsible()) {
				s.setCollapsed(true);
				return;
			}
	}

	// ---------------------------------------------------------------- layout

	private boolean horizontal() {
		return getOrientation() != Orientation.VERTICAL;
	}

	private double dividerThickness() {
		if (dividers.isEmpty())
			return 0;
		Insets p = dividers.get(0).getPadding();
		double t = horizontal() ? p.getLeft() + p.getRight() : p.getTop() + p.getBottom();
		if (t <= 0)
			t = Math.max(p.getLeft() + p.getRight(), p.getTop() + p.getBottom());
		return snapSizeAlong(t > 0 ? t : DEFAULT_DIVIDER);
	}

	private double[] mins() {
		boolean hz = horizontal();
		double[] m = new double[items.size()];
		for (int i = 0; i < m.length; i++) {
			SplitSlot s = slots.get(i);
			Node c = items.get(i);
			m[i] = s.getMin() >= 0 ? s.getMin() : hz ? c.minWidth(-1) : c.minHeight(-1);
		}
		return m;
	}

	@Override
	protected void layoutChildren() {
		boolean hz = horizontal();
		double x = snappedLeftInset();
		double y = snappedTopInset();
		double w = getWidth() - x - snappedRightInset();
		double h = getHeight() - y - snappedBottomInset();
		double t = dividerThickness();
		int n = items.size();
		double available = Math.max(0, (hz ? w : h) - t * Math.max(0, n - 1));
		double[] mins = mins();
		double[] s = SplitLayout.sizes(slots, mins, available);
		lastSizes = s;
		lastMins = mins;
		lastAvailable = available;

		double pos = 0;
		for (int i = 0; i < n; i++) {
			Node c = items.get(i);
			double start = snapAlong(pos);
			double len = snapAlong(pos + s[i]) - start;
			c.setVisible(!slots.get(i).isCollapsed());
			if (hz)
				c.resizeRelocate(x + start, y, len, h);
			else
				c.resizeRelocate(x, y + start, w, len);
			pos += s[i];
			if (i < n - 1) {
				Region d = dividers.get(i);
				double ds = snapAlong(pos);
				if (hz)
					d.resizeRelocate(x + ds, y, t, h);
				else
					d.resizeRelocate(x, y + ds, w, t);
				pos += t;
			}
		}
	}

	private double snapAlong(double v) {
		return horizontal() ? snapPositionX(v) : snapPositionY(v);
	}

	private double snapSizeAlong(double v) {
		return horizontal() ? snapSizeX(v) : snapSizeY(v);
	}

	@Override
	protected double computeMinWidth(double height) {
		return horizontal() ? sumAlong(true) : maxAcross(true);
	}

	@Override
	protected double computeMinHeight(double width) {
		return horizontal() ? maxAcross(false) : sumAlong(true);
	}

	@Override
	protected double computePrefWidth(double height) {
		return horizontal() ? sumAlong(false) : maxAcross(false);
	}

	@Override
	protected double computePrefHeight(double width) {
		return horizontal() ? maxAcross(false) : sumAlong(false);
	}

	/** Sum along the orientation: the minimums or the preferred lengths. */
	private double sumAlong(boolean min) {
		boolean hz = horizontal();
		double[] mins = mins();
		double total = dividerThickness() * Math.max(0, items.size() - 1);
		for (int i = 0; i < items.size(); i++) {
			SplitSlot s = slots.get(i);
			if (s.isCollapsed())
				continue;
			Node c = items.get(i);
			double v = min ? mins[i]
					: s.getMode() == Mode.PIXELS ? s.getValue() : hz ? c.prefWidth(-1) : c.prefHeight(-1);
			total += Math.max(mins[i], v);
		}
		return total + (hz ? snappedLeftInset() + snappedRightInset() : snappedTopInset() + snappedBottomInset());
	}

	/** The largest minimum (or preferred) size across the orientation. */
	private double maxAcross(boolean min) {
		boolean hz = horizontal();
		double m = 0;
		for (int i = 0; i < items.size(); i++) {
			if (slots.get(i).isCollapsed())
				continue;
			Node c = items.get(i);
			double v = hz ? (min ? c.minHeight(-1) : c.prefHeight(-1)) : (min ? c.minWidth(-1) : c.prefWidth(-1));
			m = Math.max(m, v);
		}
		return m + (hz ? snappedTopInset() + snappedBottomInset() : snappedLeftInset() + snappedRightInset());
	}

	// ---------------------------------------------------------------- dividers

	private Region createDivider(int index) {
		Region d = new Region();
		d.getStyleClass().addAll("split-pane-divider", "multi-split-pane-divider");
		d.setCursor(horizontal() ? Cursor.H_RESIZE : Cursor.V_RESIZE);
		d.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
			if (e.getButton() != MouseButton.PRIMARY)
				return;
			dragStart = horizontal() ? e.getSceneX() : e.getSceneY();
			dragSizes = lastSizes.clone();
			e.consume();
		});
		d.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
			if (dragSizes == null || dragSizes.length != items.size())
				return;
			double delta = (horizontal() ? e.getSceneX() : e.getSceneY()) - dragStart;
			SplitLayout.drag(slots, lastMins, lastAvailable, dragSizes, index, delta);
			e.consume();
		});
		d.addEventHandler(MouseEvent.MOUSE_RELEASED, e -> dragSizes = null);
		d.addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
			if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
				toggleCollapse(index);
				e.consume();
			}
		});
		return d;
	}

	private void updateOrientation() {
		boolean hz = horizontal();
		pseudoClassStateChanged(HORIZONTAL, hz);
		pseudoClassStateChanged(VERTICAL, !hz);
		if (dividers != null)
			for (Region d : dividers)
				d.setCursor(hz ? Cursor.H_RESIZE : Cursor.V_RESIZE);
	}
}
