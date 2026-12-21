package cz.bliksoft.javautils.fx.controls.split;

import java.util.ArrayList;
import java.util.List;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;

/**
 * How one item of a {@link MultiSplitPane} is sized.
 * <ul>
 * <li>{@link #pixels(double)}: a fixed length (sidebars). It keeps its length
 * when the pane is resized, as long as there is room.</li>
 * <li>{@link #percent(double)}: a share of what the pixel slots leave.</li>
 * <li>{@link #rest()}: what is left after the pixel and percent slots (several
 * rest slots share it equally).</li>
 * </ul>
 * The user can change the value by dragging a divider. The minimum is the
 * content's minimum width (or height) unless {@link #min(double)} sets one.
 */
public final class SplitSlot {

	public enum Mode {
		PIXELS, PERCENT, REST
	}

	private final Mode mode;
	private final DoubleProperty value;
	private final BooleanProperty collapsed = new SimpleBooleanProperty(this, "collapsed", false);
	private double min = -1;
	private double max = Double.MAX_VALUE;
	private boolean collapsible;

	private SplitSlot(Mode mode, double value) {
		this.mode = mode;
		this.value = new SimpleDoubleProperty(this, "value", value);
	}

	/** A slot with a length in pixels. */
	public static SplitSlot pixels(double size) {
		return new SplitSlot(Mode.PIXELS, size);
	}

	/** A slot with a share (0–100) of the length the pixel slots leave. */
	public static SplitSlot percent(double share) {
		return new SplitSlot(Mode.PERCENT, share);
	}

	/** A slot taking the remaining length. */
	public static SplitSlot rest() {
		return new SplitSlot(Mode.REST, 0);
	}

	/** Minimum length; without it, the minimum size of the content is used. */
	public SplitSlot min(double min) {
		this.min = min;
		return this;
	}

	public SplitSlot max(double max) {
		this.max = max;
		return this;
	}

	/** Allows hiding the slot by a double-click on its divider. */
	public SplitSlot collapsible(boolean collapsible) {
		this.collapsible = collapsible;
		return this;
	}

	public Mode getMode() {
		return mode;
	}

	/** Pixels or percent, depending on the mode; unused for {@link Mode#REST}. */
	public DoubleProperty valueProperty() {
		return value;
	}

	public double getValue() {
		return value.get();
	}

	public void setValue(double v) {
		value.set(v);
	}

	public BooleanProperty collapsedProperty() {
		return collapsed;
	}

	public boolean isCollapsed() {
		return collapsed.get();
	}

	public void setCollapsed(boolean c) {
		collapsed.set(c && collapsible);
	}

	/** The configured minimum, or a negative number when the content decides. */
	public double getMin() {
		return min;
	}

	public double getMax() {
		return max;
	}

	public boolean isCollapsible() {
		return collapsible;
	}

	/**
	 * A slot from text: {@code px:220}, {@code pct:30} or {@code rest}; blank
	 * gives {@code rest}.
	 *
	 * @throws IllegalArgumentException for other text
	 */
	public static SplitSlot parse(String text) {
		String t = text == null ? "" : text.trim();
		if (t.isEmpty() || t.equals("rest"))
			return rest();
		try {
			if (t.startsWith("px:"))
				return pixels(Double.parseDouble(t.substring(3).trim()));
			if (t.startsWith("pct:"))
				return percent(Double.parseDouble(t.substring(4).trim()));
		} catch (NumberFormatException e) {
			// reported below
		}
		throw new IllegalArgumentException("Slot must be px:<pixels>, pct:<percent> or rest: " + text);
	}

	// ---------------------------------------------------------------- state

	/**
	 * The values of the slots as text, for example {@code px:220,rest,pct:30}.
	 */
	public static String encodeValues(List<SplitSlot> slots) {
		StringBuilder sb = new StringBuilder();
		for (SplitSlot s : slots) {
			if (sb.length() > 0)
				sb.append(',');
			switch (s.mode) {
			case PIXELS -> sb.append("px:").append(s.getValue());
			case PERCENT -> sb.append("pct:").append(s.getValue());
			case REST -> sb.append("rest");
			}
		}
		return sb.toString();
	}

	/** The indexes of the collapsed slots, for example {@code 0,2}. */
	public static String encodeCollapsed(List<SplitSlot> slots) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < slots.size(); i++)
			if (slots.get(i).isCollapsed()) {
				if (sb.length() > 0)
					sb.append(',');
				sb.append(i);
			}
		return sb.toString();
	}

	/**
	 * Sets the values saved by {@link #encodeValues}. Nothing changes when the
	 * text does not fit the slots (another count or other modes).
	 *
	 * @return whether the values were applied
	 */
	public static boolean decodeValues(String text, List<SplitSlot> slots) {
		if (text == null || text.isBlank())
			return false;
		String[] parts = text.split(",");
		if (parts.length != slots.size())
			return false;
		List<Double> values = new ArrayList<>();
		for (int i = 0; i < parts.length; i++) {
			String p = parts[i].trim();
			SplitSlot s = slots.get(i);
			String prefix = switch (s.mode) {
			case PIXELS -> "px:";
			case PERCENT -> "pct:";
			case REST -> "rest";
			};
			if (!p.startsWith(prefix))
				return false;
			if (s.mode == Mode.REST) {
				if (!p.equals("rest"))
					return false;
				values.add(0d);
				continue;
			}
			try {
				double v = Double.parseDouble(p.substring(prefix.length()));
				if (!Double.isFinite(v) || v < 0)
					return false;
				values.add(v);
			} catch (NumberFormatException e) {
				return false;
			}
		}
		for (int i = 0; i < slots.size(); i++)
			if (slots.get(i).mode != Mode.REST)
				slots.get(i).setValue(values.get(i));
		return true;
	}

	/** Sets the collapsed flags saved by {@link #encodeCollapsed}. */
	public static void decodeCollapsed(String text, List<SplitSlot> slots) {
		boolean[] c = new boolean[slots.size()];
		if (text != null)
			for (String p : text.split(",")) {
				try {
					int i = Integer.parseInt(p.trim());
					if (i >= 0 && i < c.length)
						c[i] = true;
				} catch (NumberFormatException ignored) {
				}
			}
		for (int i = 0; i < c.length; i++)
			slots.get(i).setCollapsed(c[i]);
	}
}
