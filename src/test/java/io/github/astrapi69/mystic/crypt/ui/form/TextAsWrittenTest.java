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
package io.github.astrapi69.mystic.crypt.ui.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.mystic.crypt.panel.dbtree.LookAwareTreeNodeCellRenderer;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * {@link TextAsWritten} lets a name stand on the screen as it stands in the file. A component that
 * took its text as markup keeps the view of it at the property {@link BasicHTML#propertyKey}, which
 * is what these tests look at
 */
class TextAsWrittenTest
{

	/** A name with characters that mean something in markup */
	private static final String NAME = "<html><b>bold</b> & more";

	private static void assertAsWritten(final Component shown)
	{
		assertEquals(NAME, ((JLabel)shown).getText());
		assertNull(((JComponent)shown).getClientProperty(BasicHTML.propertyKey),
			"the text was taken as markup");
	}

	@Test
	@DisplayName("a label shows its first text and every later one as written")
	void aLabelShowsItsTextAsWritten()
	{
		JLabel label = TextAsWritten.label(NAME);
		assertAsWritten(label);

		label.setText(" ");
		label.setText(NAME);

		assertAsWritten(label);
		assertNotNull(new JLabel(NAME).getClientProperty(BasicHTML.propertyKey),
			"a plain label takes it as markup, so the property tells the two apart");
	}

	@Test
	@DisplayName("a table shows its cells as written, also after the look has changed")
	void aTableShowsItsCellsAsWritten_alsoAfterTheLookHasChanged() throws Exception
	{
		LookAndFeel before = UIManager.getLookAndFeel();
		try
		{
			UIManager.setLookAndFeel("javax.swing.plaf.metal.MetalLookAndFeel");
			JTable table = TextAsWritten
				.inTheCellsOf(new JTable(new Object[][] { { NAME } }, new Object[] { "Name" }));
			assertAsWritten(table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0));

			UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
			SwingUtilities.updateComponentTreeUI(table);

			assertAsWritten(table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0));
		}
		finally
		{
			UIManager.setLookAndFeel(before);
		}
	}

	@Test
	@DisplayName("a list shows its rows as written")
	void aListShowsItsRowsAsWritten()
	{
		DefaultListCellRenderer renderer = TextAsWritten.on(new DefaultListCellRenderer());

		assertAsWritten(
			renderer.getListCellRendererComponent(new JList<>(), NAME, 0, false, false));
	}

	@ParameterizedTest(name = "selected: {0}")
	@ValueSource(booleans = { false, true })
	@DisplayName("the tree of the database shows the name of a node as written")
	void theTreeOfTheDatabaseShowsTheNameOfANodeAsWritten(final boolean selected)
	{
		BaseTreeNode<GenericTreeElement<List<String>>, Long> node = BaseTreeNode
			.<GenericTreeElement<List<String>>, Long> builder().id(1L)
			.value(GenericTreeElement.<List<String>> builder().name(NAME).build())
			.displayValue(NAME).build();

		Component shown = new LookAwareTreeNodeCellRenderer<List<String>, Long>()
			.getTreeCellRendererComponent(new JTree(), new DefaultMutableTreeNode(node), selected,
				false, true, 0, false);

		assertAsWritten(shown);
		assertEquals(NAME, node.getDisplayValue(), "the node keeps its name");
	}

	@Test
	@DisplayName("a node shown by its icon alone has no text beside it")
	void aNodeShownByItsIconAlone_hasNoTextBesideIt()
	{
		BaseTreeNode<GenericTreeElement<List<String>>, Long> node = BaseTreeNode
			.<GenericTreeElement<List<String>>, Long> builder().id(1L)
			.value(GenericTreeElement.<List<String>> builder().name(NAME)
				.iconPath("io/github/astrapi69/silk/icons/book.png").withText(false).build())
			.displayValue(NAME).build();

		Component shown = new LookAwareTreeNodeCellRenderer<List<String>, Long>()
			.getTreeCellRendererComponent(new JTree(), node, false, false, true, 0, false);

		assertEquals("", ((JLabel)shown).getText());
	}

	@Test
	@DisplayName("a message shows each of its lines as written")
	void aMessageShowsEachOfItsLinesAsWritten()
	{
		JOptionPane pane = TextAsWritten.on(new JOptionPane());
		pane.setMessage("this one was not read:\n" + NAME);

		List<JLabel> lines = labelsIn(pane).stream().filter(label -> NAME.equals(label.getText()))
			.toList();

		assertEquals(1, lines.size(), "the line with the name");
		assertAsWritten(lines.getFirst());
	}

	private static List<JLabel> labelsIn(final Container container)
	{
		List<JLabel> labels = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel label)
			{
				labels.add(label);
			}
			else if (child instanceof Container inner)
			{
				labels.addAll(labelsIn(inner));
			}
		}
		return labels;
	}

	@ParameterizedTest(name = "[{0}]")
	@CsvSource(quoteCharacter = '|', value = { "||, ||", "id_ed25519.pem, id_ed25519.pem",
			"Tom & Jerry, Tom &amp; Jerry", "&lt;, &amp;lt;", "a <b> c, a &lt;b&gt; c",
			"it's \"it\", it&#39;s &quot;it&quot;" })
	@DisplayName("inside markup every character of a name is spelled out")
	void insideMarkupEveryCharacterIsSpelledOut(final String name, final String expected)
	{
		assertEquals(expected, TextAsWritten.inMarkup(name));
	}

	@Test
	@DisplayName("inside markup a line break is a space and a character that cannot be seen is a question mark")
	void insideMarkupALineBreakIsASpace()
	{
		assertEquals("one two three four?",
			TextAsWritten.inMarkup("one\ntwo\r\nthree\tfour\u202e"));
	}

	/** A table that is not built through the class would show the next name of a file as markup */
	@Test
	@DisplayName("every table of the application and of its plugins shows its cells as written")
	void everyTableOfTheApplicationShowsItsCellsAsWritten() throws IOException
	{
		Pattern table = Pattern.compile("\\bnew\\s+(?:Generic)?JTable\\b");
		Pattern asWritten = Pattern
			.compile("TextAsWritten\\s*\\.\\s*inTheCellsOf\\(\\s*new\\s+(?:Generic)?JTable\\b");
		int tables = 0;
		List<String> others = new ArrayList<>();
		for (Path source : mainSources())
		{
			String code = Files.readString(source, StandardCharsets.UTF_8);
			int all = countOf(table, code);
			tables += all;
			if (all != countOf(asWritten, code))
			{
				others.add(source.toString());
			}
		}

		assertTrue(tables > 10, "only " + tables + " tables were found in the sources");
		assertEquals(List.of(), others, "build these through TextAsWritten.inTheCellsOf");
	}

	private static int countOf(final Pattern pattern, final String code)
	{
		Matcher matcher = pattern.matcher(code);
		int count = 0;
		while (matcher.find())
		{
			count++;
		}
		return count;
	}

	private static List<Path> mainSources() throws IOException
	{
		List<Path> roots = new ArrayList<>(List.of(Path.of("src/main/java")));
		try (Stream<Path> plugins = Files.list(Path.of("plugins")))
		{
			plugins.map(plugin -> plugin.resolve("src/main/java")).filter(Files::isDirectory)
				.forEach(roots::add);
		}
		assertFalse(roots.size() < 10, "the plugins were not found: " + roots);
		List<Path> sources = new ArrayList<>();
		for (Path root : roots)
		{
			try (Stream<Path> files = Files.walk(root))
			{
				files.filter(file -> file.toString().endsWith(".java")).forEach(sources::add);
			}
		}
		return sources;
	}
}
