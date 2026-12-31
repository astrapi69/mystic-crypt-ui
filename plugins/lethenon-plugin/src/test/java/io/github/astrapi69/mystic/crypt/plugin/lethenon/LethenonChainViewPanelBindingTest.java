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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.Genesis;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The chain view keeps its state in its model: the rows it shows are the rows the replay produced,
 * the table holds exactly those, and a refused chain leaves no row behind.
 */
class LethenonChainViewPanelBindingTest
{

	@TempDir
	File configurationDirectory;

	@TempDir
	File chainDirectory;

	@BeforeEach
	void useATemporaryConfigurationDirectory()
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
	}

	@AfterEach
	void releaseTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	@Test
	@DisplayName("the chain view starts with the configured chain file")
	void thePanel_startsWithTheConfiguredChainFile() throws Exception
	{
		PluginSettingsStore.save(configurationDirectory, LethenonSettingsContribution.PLUGIN_ID,
			new LethenonSettingsContribution().getDefaults(),
			Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, "/tmp/configured.lethenon"));

		LethenonChainViewPanel panel = new LethenonChainViewPanel();

		assertEquals("/tmp/configured.lethenon", panel.getModelObject().getChainFile());
	}

	@Test
	@DisplayName("an accepted chain fills the model and the table with one row per block")
	void showing_anAcceptedChain_fillsTheRows() throws Exception
	{
		LethenonChainViewPanel panel = new LethenonChainViewPanel();
		panel.getModelObject().setChainFile(aGenesisOnlyChain().toString());

		panel.onShow();

		assertEquals(1, panel.getModelObject().getRows().size());
		assertTrue(
			panel.getModelObject().getRows().getFirst().pun().startsWith("only the genesis"));
		assertEquals(panel.getModelObject().getRows(), panel.getTableModel().getData(),
			"the table shows exactly what the model holds");
		assertEquals("the chain was accepted: 1 block", panel.getModelObject().getResultText());
	}

	@Test
	@DisplayName("a refused chain empties the table and says why")
	void showing_aMissingChain_leavesNoRows() throws Exception
	{
		LethenonChainViewPanel panel = new LethenonChainViewPanel();
		panel.getModelObject().setChainFile(aGenesisOnlyChain().toString());
		panel.onShow();
		panel.getModelObject()
			.setChainFile(new File(chainDirectory, "not-written-yet.lethenon").getAbsolutePath());

		panel.onShow();

		assertEquals(List.of(), panel.getModelObject().getRows(),
			"the rows of the chain shown before must not stay next to a refusal");
		assertEquals(0, panel.getTableModel().getRowCount());
		assertTrue(panel.getModelObject().getResultText().startsWith("the chain was refused"),
			panel.getModelObject().getResultText());
		assertTrue(panel.getModelObject().getResultText().contains("not-written-yet.lethenon"),
			panel.getModelObject().getResultText());
	}

	/**
	 * The table on the screen draws and scrolls what it was told about, and keeps the chosen line
	 * until it is told that the lines are others
	 */
	@Test
	@DisplayName("the table is told when the blocks are listed and when they are taken away")
	void showing_aRefusedChainAfterAnAcceptedOne_takesTheChosenLineAway() throws Exception
	{
		LethenonChainViewPanel panel = new LethenonChainViewPanel();
		JTable table = Windows.component(panel, "tblBlocks", JTable.class);
		List<Integer> told = new ArrayList<>();
		panel.getTableModel().addTableModelListener(event -> told.add(table.getRowCount()));
		panel.getModelObject().setChainFile(aGenesisOnlyChain().toString());
		panel.onShow();
		assertEquals(1, told.isEmpty() ? null : told.getLast(), "the table was told of the block");
		table.setRowSelectionInterval(0, 0);
		panel.getModelObject()
			.setChainFile(new File(chainDirectory, "not-written-yet.lethenon").getAbsolutePath());

		panel.onShow();

		assertEquals(0, told.getLast(), "the table was told that the block is gone");
		assertEquals(-1, table.getSelectedRow(), "no line is chosen in an empty table");
	}

	/**
	 * The pun of a block is a text of whoever mined it, and up to 8.18.2 showing such a text could
	 * ask a server for a picture it named (GHSA-qg44-54rf-54v6). A plain label asks for a second
	 * picture afterwards, so that a server which hears nothing at all fails the test
	 */
	@Test
	@DisplayName("a pun with a picture in it asks no server when the blocks are listed")
	void showing_aChainWhosePunNamesAPicture_asksNoServer() throws Exception
	{
		BlockingQueue<String> requests = new LinkedBlockingQueue<>();
		HttpServer server = HttpServer
			.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			requests.add(exchange.getRequestURI().getPath());
			exchange.sendResponseHeaders(404, -1);
			exchange.close();
		});
		server.start();
		try
		{
			String address = "http://" + server.getAddress().getAddress().getHostAddress() + ":"
				+ server.getAddress().getPort();
			String pun = "<html>a pun<img src=" + address + "/seen.png>";
			LethenonChainViewPanel panel = new LethenonChainViewPanel();
			panel.getModelObject().setChainFile(aGenesisOnlyChain(pun).toString());

			panel.onShow();
			assertTrue(panel.getModelObject().getRows().getFirst().pun().startsWith(pun));
			paint(Windows.component(panel, "tblBlocks", JTable.class));
			paint(new JLabel("<html><img src=" + address + "/of-the-test.png>"));

			assertEquals("/of-the-test.png", requests.poll(20, TimeUnit.SECONDS),
				"the first request the server got");
			assertEquals(List.of(), List.copyOf(requests), "the requests after it");
		}
		finally
		{
			server.stop(0);
		}
	}

	private static void paint(final JComponent component)
	{
		component.setSize(component.getPreferredSize());
		component.doLayout();
		Graphics graphics = new BufferedImage(component.getWidth(), component.getHeight(),
			BufferedImage.TYPE_INT_RGB).createGraphics();
		component.paint(graphics);
		graphics.dispose();
	}

	private Path aGenesisOnlyChain() throws Exception
	{
		return aGenesisOnlyChain("only the genesis");
	}

	private Path aGenesisOnlyChain(final String pun) throws Exception
	{
		BlockBody genesis = Genesis.candidate(Chain.TEST_IDENTIFIER, pun, 1_759_000_000_000L);
		Path chainFile = new File(chainDirectory, "chain.lethenon").toPath();
		LethenonFixtures.written(chainFile, List.of(genesis));
		return chainFile;
	}
}
