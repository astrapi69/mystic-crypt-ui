/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.CellRendererPane;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JViewport;
import javax.swing.RootPaneContainer;
import javax.swing.ScrollPaneConstants;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Pause;

/**
 * What a user cannot read or reach in a window as it is laid out: a component that ends outside the
 * one that holds it, two neighbours on the same pixels, a label, button or combo box narrower or
 * lower than its text needs, and scrolled content without a scroll bar that reaches the rest. The
 * arrow buttons inside a spinner are placed by the look and are not compared with each other.
 * <p>
 * Read from the sizes the layout gave, on the event dispatch thread. How the text is painted is not
 * looked at.
 */
final class CutOffContent
{

	private static final long LAID_OUT_TIMEOUT_MILLIS = 5000;

	private static final int READ_INTERVAL_MILLIS = 50;

	private CutOffContent()
	{
	}

	/**
	 * Every defect of a window of the desktop, read once it stands still and its content is laid
	 * out for the size it has. The window manager can give a window that was just shown another
	 * size; the window has that size at once and lays its content out in a later step of the event
	 * dispatch thread. A reading between the two finds a content larger than its window, which
	 * nobody gets to see (#1496)
	 *
	 * @param window
	 *            the window, showing
	 * @return the defects, empty when everything is readable and reachable
	 * @throws AssertionError
	 *             if the window does not stand still, or its content is not laid out in time
	 */
	static List<String> onceLaidOut(final Window window)
	{
		UiTestSpeed.awaitSettled(window);
		long deadline = System.currentTimeMillis() + LAID_OUT_TIMEOUT_MILLIS;
		while (System.currentTimeMillis() < deadline)
		{
			List<String> defects = GuiActionRunner
				.execute(() -> isLaidOut(window) ? of(window) : null);
			if (defects != null)
			{
				return defects;
			}
			Pause.pause(READ_INTERVAL_MILLIS);
		}
		throw new AssertionError(
			"the content of " + nameOf(window) + " was not laid out for " + window.getWidth() + "x"
				+ window.getHeight() + " within " + LAID_OUT_TIMEOUT_MILLIS + " ms");
	}

	/** Whether the root pane, which holds everything in the window, fills it */
	private static boolean isLaidOut(final Window window)
	{
		if (!(window instanceof RootPaneContainer container))
		{
			return true;
		}
		Insets frame = window.getInsets();
		return container.getRootPane().getBounds().equals(
			new Rectangle(frame.left, frame.top, window.getWidth() - frame.left - frame.right,
				window.getHeight() - frame.top - frame.bottom));
	}

	/**
	 * Every defect of the window, each naming the component and the pixels
	 *
	 * @param window
	 *            the window, showing
	 * @return the defects, empty when everything is readable and reachable
	 */
	static List<String> of(final Container window)
	{
		List<String> defects = new ArrayList<>();
		collect(window, defects);
		return defects;
	}

	private static void collect(final Container container, final List<String> defects)
	{
		if (container instanceof JScrollPane scrollPane)
		{
			unreachable(scrollPane, defects);
		}
		List<Component> children = visibleChildrenOf(container);
		for (Component child : children)
		{
			outside(container, child, defects);
			textCut(child, defects);
			if (child instanceof Container nested && !(child instanceof JComboBox))
			{
				collect(nested, defects);
			}
		}
		if (!(container instanceof JLayeredPane) && !(container instanceof JScrollPane)
			&& !(container instanceof JSpinner))
		{
			overlapping(children, defects);
		}
	}

	private static List<Component> visibleChildrenOf(final Container container)
	{
		List<Component> children = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (child.isVisible() && !(child instanceof CellRendererPane))
			{
				children.add(child);
			}
		}
		return children;
	}

	private static void outside(final Container parent, final Component child,
		final List<String> defects)
	{
		if (parent instanceof JViewport)
		{
			return;
		}
		Rectangle room = new Rectangle(parent.getSize());
		if (!child.getBounds().isEmpty() && !room.contains(child.getBounds()))
		{
			defects.add(nameOf(child) + " at " + edges(child.getBounds()) + " ends outside "
				+ nameOf(parent) + " of " + room.width + "x" + room.height);
		}
	}

	private static void overlapping(final List<Component> children, final List<String> defects)
	{
		for (int first = 0; first < children.size(); first++)
		{
			for (int second = first + 1; second < children.size(); second++)
			{
				Rectangle one = children.get(first).getBounds();
				Rectangle other = children.get(second).getBounds();
				if (one.intersects(other))
				{
					defects.add(nameOf(children.get(first)) + " at " + edges(one) + " overlaps "
						+ nameOf(children.get(second)) + " at " + edges(other));
				}
			}
		}
	}

	private static void textCut(final Component component, final List<String> defects)
	{
		String text = textOf(component);
		if (text == null || text.isEmpty())
		{
			return;
		}
		Dimension needed = neededBy((JComponent)component);
		if (component.getWidth() < needed.width || component.getHeight() < needed.height)
		{
			defects.add(nameOf(component) + " is " + component.getWidth() + "x"
				+ component.getHeight() + ", its text needs " + needed.width + "x" + needed.height);
		}
	}

	/** What the text needs, whatever size was preferred for the component by hand */
	private static Dimension neededBy(final JComponent component)
	{
		if (component.getClientProperty(BasicHTML.propertyKey)instanceof View html
			&& 0 < component.getWidth())
		{
			html.setSize(
				component.getWidth() - component.getInsets().left - component.getInsets().right, 0);
			return new Dimension((int)Math.ceil(html.getMinimumSpan(View.X_AXIS)),
				(int)Math.ceil(html.getPreferredSpan(View.Y_AXIS)));
		}
		return component.getUI().getPreferredSize(component);
	}

	private static void unreachable(final JScrollPane scrollPane, final List<String> defects)
	{
		Component view = scrollPane.getViewport().getView();
		if (view == null)
		{
			return;
		}
		Dimension room = scrollPane.getViewport().getExtentSize();
		if (room.width < view.getMinimumSize().width && scrollPane
			.getHorizontalScrollBarPolicy() == ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER)
		{
			defects.add(nameOf(view) + " needs " + view.getMinimumSize().width
				+ " pixels of width, " + nameOf(scrollPane) + " shows " + room.width
				+ " and has no scroll bar for the rest");
		}
		if (room.height < view.getHeight() && scrollPane
			.getVerticalScrollBarPolicy() == ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER)
		{
			defects.add(
				nameOf(view) + " is " + view.getHeight() + " pixels high, " + nameOf(scrollPane)
					+ " shows " + room.height + " and has no scroll bar for the rest");
		}
	}

	private static String textOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return label.getText();
		}
		if (component instanceof AbstractButton button)
		{
			return button.getText();
		}
		if (component instanceof JComboBox<?> comboBox && comboBox.getSelectedItem() != null)
		{
			return comboBox.getSelectedItem().toString();
		}
		return null;
	}

	private static String nameOf(final Component component)
	{
		String text = textOf(component);
		return component.getClass().getSimpleName()
			+ (component.getName() == null ? "" : " " + component.getName())
			+ (text == null || text.isEmpty() ? "" : " '" + text + "'");
	}

	private static String edges(final Rectangle bounds)
	{
		return bounds.x + "," + bounds.y + " to " + (bounds.x + bounds.width) + ","
			+ (bounds.y + bounds.height);
	}
}
