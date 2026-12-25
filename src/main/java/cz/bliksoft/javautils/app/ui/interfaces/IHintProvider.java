package cz.bliksoft.javautils.app.ui.interfaces;

import javafx.beans.value.ObservableValue;

/**
 * Implemented by a component that offers a short hint about itself, e.g. the
 * file it edits - shown as the tooltip of its tab header
 * ({@code ContextTabPane}) and similar places.
 */
public interface IHintProvider {

	/**
	 * @return the hint, observable; its value may be {@code null} or blank for no
	 *         hint
	 */
	ObservableValue<String> hintProperty();
}
