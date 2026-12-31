/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;

/** {@link NoticeStrip} shows what the plugins say, and takes no room when they say nothing */
class NoticeStripTest
{

	private final List<String> done = new ArrayList<>();

	private final List<PluginNotice> dismissed = new ArrayList<>();

	private final PluginNotice expires = new PluginNotice("The key expires on 2028-10-09",
		"Show the Key", () -> done.add("shown"));

	private final PluginNotice full = new PluginNotice("<html><b>The medium is full", "Look",
		() -> done.add("looked"));

	private NoticeStrip strip;

	@BeforeEach
	void aStripWithoutANotice() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> strip = new NoticeStrip(dismissed::add));
	}

	private void show(final PluginNotice... notices) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> strip.showNotices(List.of(notices)));
	}

	private void press(final String button) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> find(button, JButton.class).orElseThrow().doClick());
	}

	private <T extends Component> Optional<T> find(final String name, final Class<T> type)
	{
		return under(strip).stream().filter(component -> name.equals(component.getName()))
			.map(type::cast).findFirst();
	}

	private static List<Component> under(final Container parent)
	{
		List<Component> found = new ArrayList<>();
		for (Component child : parent.getComponents())
		{
			found.add(child);
			if (child instanceof Container container)
			{
				found.addAll(under(container));
			}
		}
		return found;
	}

	private String textOf(final String label)
	{
		return find(label, JLabel.class).map(JLabel::getText).orElse(null);
	}

	@Test
	@DisplayName("without a notice the strip is not there, before the first and after the last")
	void withoutANotice_theStripIsNotThere() throws Exception
	{
		assertFalse(strip.isVisible());
		show(expires);
		assertTrue(strip.isVisible());

		show();

		assertFalse(strip.isVisible());
		assertEquals(0, strip.getComponentCount());
	}

	@Test
	@DisplayName("each notice has its row, with a sign, its text and its two buttons")
	void eachNotice_hasItsRow() throws Exception
	{
		show(expires, full);

		assertEquals(expires.text(), textOf("lblNotice1"));
		assertNotNull(find("lblNotice1", JLabel.class).orElseThrow().getIcon());
		assertEquals("Show the Key", find("btnNotice1", JButton.class).orElseThrow().getText());
		assertEquals("Dismiss", find("btnDismissNotice1", JButton.class).orElseThrow().getText());
		assertEquals("Look", find("btnNotice2", JButton.class).orElseThrow().getText());
	}

	@Test
	@DisplayName("a text that looks like markup is shown as it is written")
	void aTextLikeMarkup_isShownAsWritten() throws Exception
	{
		show(full);

		JLabel label = find("lblNotice1", JLabel.class).orElseThrow();
		assertEquals(full.text(), label.getText());
		assertNull(label.getClientProperty(BasicHTML.propertyKey));
		assertFalse(label.getToolTipText().toLowerCase().startsWith("<html><b>"),
			label.getToolTipText());
	}

	@Test
	@DisplayName("the button of a notice does what the plugin said, and the notice stays")
	void theButton_runsTheAction() throws Exception
	{
		show(expires, full);

		press("btnNotice2");

		assertEquals(List.of("looked"), done);
		assertEquals(2, strip.getComponentCount());
		assertEquals(List.of(), dismissed);
	}

	@Test
	@DisplayName("a dismissed notice goes alone, and the strip goes with the last one")
	void dismissing_takesTheRowAway() throws Exception
	{
		show(expires, full);

		press("btnDismissNotice1");

		assertEquals(List.of(expires), dismissed);
		assertNull(textOf("lblNotice1"));
		assertEquals(full.text(), textOf("lblNotice2"));
		assertTrue(strip.isVisible());

		press("btnDismissNotice2");

		assertEquals(List.of(expires, full), dismissed);
		assertFalse(strip.isVisible());
	}
}
