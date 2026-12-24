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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.io.File;
import java.util.Arrays;
import java.util.List;

import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.table.TableCellRenderer;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.EntryIcons;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;

/**
 * The icon column of the entry table is wide enough for what it shows, in every look the
 * application offers: its width is at least the preferred width of the widest icon cell and of the
 * header cell. A column narrower than that clips the icon or the header text, which the test of its
 * narrowness against the Title column cannot see.
 * <p>
 * A look is applied the way a user gets it: written into the settings of a throwaway home and
 * picked up by a fresh start of the application, one start per look.
 */
class EntryTableIconColumnFitsUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/**
	 * The names of the looks the application offers: the JDK's and FlatLaf's four, except GTK+.
	 * Started in GTK+ on the runner's display the sign-in dialog's OK button stays disabled after
	 * the password is typed (run 50324567908 of 2026-12-18: the sign-in step failed, the same steps
	 * passed in the seven other looks), so no database is ever open to measure; that is its own
	 * finding and not part of what this class measures.
	 */
	static List<String> looks()
	{
		FlatLafTheme.installAll();
		return Arrays.stream(UIManager.getInstalledLookAndFeels())
			.map(UIManager.LookAndFeelInfo::getName).filter(name -> !name.startsWith("GTK"))
			.toList();
	}

	@ParameterizedTest(name = "in the look {0} the icon column holds its icon and its header")
	@MethodSource("looks")
	void theIconColumn_holdsTheIconAndTheHeader_inEveryLook(final String look) throws Exception
	{
		File configurationDirectory = new File(tempHome, ".config/mystic-crypt-ui");
		MysticCryptSettings settings = MysticCryptSettings.load(configurationDirectory);
		settings.setLookAndFeel(look);
		settings.save(configurationDirectory);
		GuiActionRunner.execute(() -> UIManager.setLookAndFeel(new MetalLookAndFeel()));
		File databaseFile = new File(tempHome, "icon-column-fits.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, "Mail Account", "mail-user", TestPasswords.throwaway());
		application.selectEntryRowByTitle(frame, "Mail Account");
		application.chooseIconOfSelectedEntry(frame, EntryIcons.choices().get(1));
		application.addEntry(frame, "Server", "root", TestPasswords.throwaway());
		application.selectEntryRowByTitle(frame, "Server");
		application.chooseIconOfSelectedEntry(frame, EntryIcons.choices().get(30));

		JTable table = frame.table().target();
		int[] measured = GuiActionRunner.execute(() -> measure(table));
		int columnWidth = measured[0];
		int widestIconCell = measured[1];
		int headerWidth = measured[2];

		String active = GuiActionRunner.execute(() -> UIManager.getLookAndFeel().getName());
		System.out.println("MEASURED icon column, look " + look + " (active: " + active + "): "
			+ columnWidth + " px wide, widest icon cell " + widestIconCell + " px, header "
			+ headerWidth + " px");
		assertTrue(widestIconCell > 0, "no icon cell was measured in " + look);
		assertTrue(columnWidth >= widestIconCell,
			"in the look " + look + " (active: " + active + ") the icon column is " + columnWidth
				+ " px wide, the widest icon cell needs " + widestIconCell
				+ " px: the icon is clipped");
		assertTrue(columnWidth >= headerWidth,
			"in the look " + look + " (active: " + active + ") the icon column is " + columnWidth
				+ " px wide, its header needs " + headerWidth + " px: the header text is clipped");
	}

	/** The width of the icon column, of its widest icon cell and of its header cell */
	private static int[] measure(final JTable table)
	{
		int widestIconCell = 0;
		for (int row = 0; row < table.getRowCount(); row++)
		{
			TableCellRenderer renderer = table.getCellRenderer(row, 0);
			Component cell = table.prepareRenderer(renderer, row, 0);
			widestIconCell = Math.max(widestIconCell, cell.getPreferredSize().width);
		}
		Component header = table.getTableHeader().getDefaultRenderer()
			.getTableCellRendererComponent(table,
				table.getColumnModel().getColumn(0).getHeaderValue(), false, false, -1, 0);
		return new int[] { table.getColumnModel().getColumn(0).getWidth(), widestIconCell,
				header.getPreferredSize().width };
	}
}
