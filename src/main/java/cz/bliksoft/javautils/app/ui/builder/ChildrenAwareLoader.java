package cz.bliksoft.javautils.app.ui.builder;

import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.scene.Node;

/**
 * A UI file loader whose attributes need the node's children: the
 * {@link UIComposer} calls {@link #afterChildren(Node, FileObject)} once all
 * children of the definition are built and attached. Nothing is laid out yet
 * at that point, and saved UI state is restored only later, so values set here
 * are defaults.
 */
public interface ChildrenAwareLoader {

	/**
	 * Called after the children of {@code definition} are attached to
	 * {@code node}, the object this loader returned.
	 */
	void afterChildren(Node node, FileObject definition);
}
