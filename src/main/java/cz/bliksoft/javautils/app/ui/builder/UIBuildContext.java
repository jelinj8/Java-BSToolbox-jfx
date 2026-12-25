package cz.bliksoft.javautils.app.ui.builder;

import cz.bliksoft.javautils.xmlfilesystem.FileObject;

public class UIBuildContext {
	public SlotResolver slotResolver = new SlotResolver();

	public ToggleGroupResolver toggleGoupResolver = new ToggleGroupResolver();

	private final AcceleratorManager accelerators = new AcceleratorManager();

	public AcceleratorManager accelerators() {
		return accelerators;
	}

	public FileObject currentBuildObject = null;

	/** The parts with an {@code id}, by id, in build order. */
	final java.util.Map<String, java.util.List<Object>> parts = new java.util.LinkedHashMap<>();

	/**
	 * {@code true} for a fragment ({@link UIComposer#buildFragment}): an id used
	 * twice fails the build. A window may repeat an id, which is then ambiguous.
	 */
	boolean uniqueIds = false;
}