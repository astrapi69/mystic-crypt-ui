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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The offline media panel reads nothing before a folder is named, holds what the user types in its
 * model, reads the typed folder when Read is pressed, and says which working folders of the
 * release-key steps are in the home it was given
 */
class OfflineMediaPanelTest
{

	@TempDir
	static Path directory;

	private static String release;

	private static Path medium;

	@TempDir
	Path userHome;

	@BeforeAll
	static void writeTheMediumWithGpg() throws IOException
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			release = home.generate("Release Test <release@example.org>", "ed25519", "cert", "2y");
			home.addSubkey(release, "ed25519", "sign", "1y");
			medium = home.writeMedium(release, directory.resolve("medium"));
		}
	}

	@Test
	@DisplayName("as the panel opens no medium is read, and the line asks for a folder")
	void opening_readsNoMedium()
	{
		OfflineMediaPanel panel = new OfflineMediaPanel(userHome);

		assertEquals("", named(panel, "txtMediumFolder", JTextField.class).getText());
		assertEquals(0, named(panel, "tblMediumKeys", JTable.class).getRowCount());
		assertEquals("No medium read yet: name the folder of a mounted offline medium",
			named(panel, "lblMediumResult", JLabel.class).getText());
		assertEquals("No working folder of the release-key steps is in " + userHome,
			named(panel, "lblWorkingCopies", JLabel.class).getText());
	}

	@Test
	@DisplayName("a typed folder lands in the model, and Read shows the key of the medium")
	void read_readsTheTypedFolder()
	{
		OfflineMediaPanel panel = new OfflineMediaPanel(userHome);

		named(panel, "txtMediumFolder", JTextField.class).setText(medium.toString());
		named(panel, "btnReadMedium", JButton.class).doClick();

		assertEquals(medium.toString(), panel.getModelObject().getMediumFolderPath());
		JTable table = named(panel, "tblMediumKeys", JTable.class);
		assertEquals(1, table.getRowCount());
		assertEquals(release.substring(release.length() - 16), table.getValueAt(0, 0));
		assertEquals("primary key", table.getValueAt(0, 2));
		assertEquals("present", table.getValueAt(0, 3));
		assertEquals("valid", table.getValueAt(0, 4));
		assertEquals("1 key(s) in " + medium + ", owner trust present",
			named(panel, "lblMediumResult", JLabel.class).getText());
		assertEquals(1, panel.getModelObject().getReport().keys().size());
	}

	@Test
	@DisplayName("Read on a folder that is not there empties the table and says why")
	void read_ofAMissingFolder_emptiesTheTable()
	{
		OfflineMediaPanel panel = new OfflineMediaPanel(userHome);
		named(panel, "txtMediumFolder", JTextField.class).setText(medium.toString());
		named(panel, "btnReadMedium", JButton.class).doClick();
		Path missing = directory.resolve("not-mounted");

		named(panel, "txtMediumFolder", JTextField.class).setText(missing.toString());
		named(panel, "btnReadMedium", JButton.class).doClick();

		assertEquals(0, named(panel, "tblMediumKeys", JTable.class).getRowCount());
		assertEquals("Could not read the offline medium " + missing + ": no folder there",
			named(panel, "lblMediumResult", JLabel.class).getText());
		assertTrue(panel.getModelObject().getReport().failed());
	}

	@Test
	@DisplayName("Read looks for the working folders again, and the line names the one that appeared")
	void read_namesTheWorkingFoldersOfTheHome() throws IOException
	{
		OfflineMediaPanel panel = new OfflineMediaPanel(userHome);
		Path workingFolder = Files.createDirectories(userHome.resolve("release-key-offline"));

		named(panel, "btnReadMedium", JButton.class).doClick();

		assertEquals(List.of(workingFolder), panel.getModelObject().getWorkingCopies());
		assertEquals("Still on this machine, for step 9 of the release-key steps to remove: "
			+ workingFolder, named(panel, "lblWorkingCopies", JLabel.class).getText());
	}

	private static <T extends Component> T named(final Container container, final String name,
		final Class<T> type)
	{
		T found = find(container, name, type);
		if (found == null)
		{
			throw new AssertionError("no " + type.getSimpleName() + " named " + name);
		}
		return found;
	}

	private static <T extends Component> T find(final Container container, final String name,
		final Class<T> type)
	{
		for (Component component : container.getComponents())
		{
			if (type.isInstance(component) && name.equals(component.getName()))
			{
				return type.cast(component);
			}
			if (component instanceof Container child)
			{
				T found = find(child, name, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}
}
