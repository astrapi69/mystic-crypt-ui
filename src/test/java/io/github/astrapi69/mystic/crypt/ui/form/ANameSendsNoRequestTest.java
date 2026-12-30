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
import static org.junit.jupiter.api.Named.named;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Stream;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.mystic.crypt.panel.dbtree.NameAsWrittenTreeNodeCellRenderer;
import io.github.astrapi69.mystic.crypt.write.DataClass;
import io.github.astrapi69.mystic.crypt.write.OverwriteDecision;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A name that names a picture on a server makes nobody ask that server (GHSA-qg44-54rf-54v6): up to
 * 8.18.2 showing such a name was enough for a request, which told the server the address and the
 * time.
 * <p>
 * The server of these tests answers on the loopback address and writes down what it was asked for.
 * After the name every test shows a picture of its own in a plain label and waits for that request,
 * so a server that hears nothing at all fails the test.
 */
class ANameSendsNoRequestTest
{

	private static final String OF_THE_TEST = "/of-the-test.png";

	private final BlockingQueue<String> requests = new LinkedBlockingQueue<>();

	private HttpServer server;

	@BeforeEach
	void startTheServer() throws Exception
	{
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			requests.add(exchange.getRequestURI().getPath());
			exchange.sendResponseHeaders(404, -1);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void stopTheServer()
	{
		server.stop(0);
	}

	/** Every way the application shows a name that somebody else wrote */
	static Stream<Named<Function<String, Component>>> placesThatShowAName()
	{
		return Stream.of(place("a label", TextAsWritten::label),
			place("the cell of a table", ANameSendsNoRequestTest::inATable),
			place("the row of a list",
				name -> TextAsWritten.on(new DefaultListCellRenderer())
					.getListCellRendererComponent(new JList<>(), name, 0, false, false)),
			place("a node of the database", ANameSendsNoRequestTest::inTheTree),
			place("the line of a message", ANameSendsNoRequestTest::inAMessage));
	}

	private static Named<Function<String, Component>> place(final String name,
		final Function<String, Component> shown)
	{
		return named(name, shown);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("placesThatShowAName")
	@DisplayName("a name with a picture in it asks no server for the picture")
	void aNameWithAPicture_asksNoServer(final Function<String, Component> place) throws Exception
	{
		paint(place.apply("<html>a name" + picture("/", "/seen.png")));

		assertNothingWasAskedFor();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "DERIVED", "PRIVATE_KEY", "IRREPLACEABLE" })
	@DisplayName("the question before a file is replaced asks no server for a picture in its name")
	void theQuestionBeforeAFileIsReplaced_asksNoServer(final DataClass dataClass) throws Exception
	{
		paint(new JLabel(OverwriteDecision.messageFor(dataClass,
			"report" + picture("&#47;", "&#47;seen.png") + ".asc")));

		assertNothingWasAskedFor();
	}

	/**
	 * A file name holds no slash, and Swing reads the entity as one. The dialogs are made on the
	 * event thread, where Swing components belong
	 */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "javax.swing.plaf.metal.MetalLookAndFeel",
			"javax.swing.plaf.nimbus.NimbusLookAndFeel",
			"com.sun.java.swing.plaf.motif.MotifLookAndFeel", "com.formdev.flatlaf.FlatLightLaf" })
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "Windows allows no such file name, so no folder there holds such a file")
	@DisplayName("a folder that holds a file with such a name asks no server when a file dialog shows it")
	void aFileDialogOverSuchAFile_asksNoServer(final String look, @TempDir final Path folder)
		throws Exception
	{
		File file = Files.createFile(folder.resolve("<html>" + picture("&#47;", "&#47;seen.png")))
			.toFile();
		LookAndFeel before = UIManager.getLookAndFeel();
		try
		{
			UIManager.setLookAndFeel(look);
			SwingUtilities.invokeAndWait(() -> {
				paint(TextAsWrittenTest.inTheList(aFileDialogOver(folder), file).orElseThrow());
				TextAsWrittenTest.inTheDetails(aFileDialogOver(folder), file)
					.ifPresent(ANameSendsNoRequestTest::paint);
			});
		}
		finally
		{
			UIManager.setLookAndFeel(before);
		}

		assertNothingWasAskedFor();
	}

	@Test
	@DisplayName("a plain label asks for the picture, in either spelling: this is what the tests look for")
	void aPlainLabel_asksForThePicture() throws Exception
	{
		paint(new JLabel("<html>a name" + picture("/", "/seen.png")));
		assertEquals("/seen.png", requests.poll(20, TimeUnit.SECONDS));

		paint(new JLabel("<html>" + picture("&#47;", "&#47;seen-too.png")));
		assertEquals("/seen-too.png", requests.poll(20, TimeUnit.SECONDS));
	}

	private String picture(final String slash, final String path)
	{
		return "<img src=http:" + slash + slash + server.getAddress().getAddress().getHostAddress()
			+ ":" + server.getAddress().getPort() + path + ">";
	}

	private void assertNothingWasAskedFor() throws InterruptedException
	{
		paint(new JLabel("<html>" + picture("/", OF_THE_TEST)));

		assertEquals(OF_THE_TEST, requests.poll(20, TimeUnit.SECONDS),
			"the first request the server got");
		assertEquals(List.of(), List.copyOf(requests), "the requests after it");
	}

	private static JFileChooser aFileDialogOver(final Path folder)
	{
		return TextAsWritten.inTheNamesOf(new JFileChooser(folder.toFile()));
	}

	private static Component inATable(final String name)
	{
		return TextAsWritten
			.inTheCellsOf(new JTable(new Object[][] { { name } }, new Object[] { "Name" }));
	}

	private static Component inTheTree(final String name)
	{
		BaseTreeNode<GenericTreeElement<List<String>>, Long> node = BaseTreeNode
			.<GenericTreeElement<List<String>>, Long> builder().id(1L)
			.value(GenericTreeElement.<List<String>> builder().name(name).build())
			.displayValue(name).build();
		return new NameAsWrittenTreeNodeCellRenderer<List<String>, Long>()
			.getTreeCellRendererComponent(new JTree(), new DefaultMutableTreeNode(node), false,
				false, true, 0, false);
	}

	private static Component inAMessage(final String name)
	{
		JOptionPane message = TextAsWritten.on(new JOptionPane());
		message.setMessage("this one was not read:\n" + name);
		return message;
	}

	private static void paint(final Component component)
	{
		Dimension size = component.getPreferredSize();
		component.setSize(Math.max(1, size.width), Math.max(1, size.height));
		layOut(component);
		Graphics graphics = new BufferedImage(component.getWidth(), component.getHeight(),
			BufferedImage.TYPE_INT_RGB).createGraphics();
		component.paint(graphics);
		graphics.dispose();
	}

	/** Without a window nobody lays out the parts, and what has no size is not painted */
	private static void layOut(final Component component)
	{
		if (component instanceof Container container)
		{
			container.doLayout();
			Stream.of(container.getComponents()).forEach(ANameSendsNoRequestTest::layOut);
		}
	}
}
