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
package io.github.astrapi69.mystic.crypt.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * Tests of the "Plugin settings" tab. Swing components can be built and driven without a display,
 * so this stays a plain unit test: the buttons are pressed the way a user would press them and the
 * result is checked on disk.
 */
class PluginSettingsPanelTest
{

	static class TestContribution implements PluginSettingsContribution
	{
		@Override
		public String getPluginId()
		{
			return "test-plugin";
		}

		@Override
		public String getDisplayName()
		{
			return "Test Plugin";
		}

		@Override
		public Map<String, String> getDefaults()
		{
			Map<String, String> defaults = new LinkedHashMap<>();
			defaults.put("first", "1");
			defaults.put("second", "two");
			return defaults;
		}

		@Override
		public String getDescription(final String key)
		{
			// a description for one key only, so the other one shows what a key without one shows
			return "first".equals(key) ? FIRST_DESCRIPTION : null;
		}
	}

	/** What the test plugin says about its key "first" */
	static final String FIRST_DESCRIPTION = "how many times the first thing happens";

	/** The tooltip the table has for a setting no description comes with */
	static final String TABLE_TOOLTIP = "only the value column is editable - the setting names are fixed by the plugin";

	/** A contribution that fails the way a plugin with a missing class would */
	static class BrokenContribution implements PluginSettingsContribution
	{
		@Override
		public String getPluginId()
		{
			throw new IllegalStateException("this plugin is broken");
		}

		@Override
		public Map<String, String> getDefaults()
		{
			return Map.of();
		}
	}

	/** A contribution that declares nothing, so there is nothing to edit */
	static class EmptyContribution implements PluginSettingsContribution
	{
		@Override
		public String getPluginId()
		{
			return "empty-plugin";
		}

		@Override
		public Map<String, String> getDefaults()
		{
			return Map.of();
		}
	}

	private static JButton button(JComponent component, String name)
	{
		if (name.equals(component.getName()) && component instanceof JButton found)
		{
			return found;
		}
		for (java.awt.Component child : component.getComponents())
		{
			if (child instanceof JComponent childComponent)
			{
				JButton found = button(childComponent, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	/** The tooltip the table shows when the mouse rests on the row of this setting */
	private static String tooltipOverTheRowOf(final PluginSettingsPanel panel, final String key)
	{
		JTable table = component(panel, "tblPluginSettings", JTable.class);
		for (int row = 0; row < table.getRowCount(); row++)
		{
			if (key.equals(table.getValueAt(row, 0)))
			{
				Rectangle cell = table.getCellRect(row, 1, true);
				MouseEvent overTheCell = new MouseEvent(table, MouseEvent.MOUSE_MOVED,
					System.currentTimeMillis(), 0, (int)cell.getCenterX(), (int)cell.getCenterY(),
					0, false);
				return table.getToolTipText(overTheCell);
			}
		}
		throw new AssertionError("the table shows no setting " + key);
	}

	private static <T extends JComponent> T component(final JComponent parent, final String name,
		final Class<T> type)
	{
		if (name.equals(parent.getName()) && type.isInstance(parent))
		{
			return type.cast(parent);
		}
		for (java.awt.Component child : parent.getComponents())
		{
			if (child instanceof JComponent childComponent)
			{
				T found = component(childComponent, name, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	@Test
	@DisplayName("the row of a setting shows the plugin's description of it as its tooltip (#886)")
	void theRowOfASettingShowsItsDescription(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		assertEquals(FIRST_DESCRIPTION, tooltipOverTheRowOf(panel, "first"),
			"the sentence the plugin wrote for this key is what the user reads over its row");
	}

	@Test
	@DisplayName("a setting without a description keeps the table's own tooltip (#886)")
	void aSettingWithoutADescriptionKeepsTheTableTooltip(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		assertEquals(TABLE_TOOLTIP, tooltipOverTheRowOf(panel, "second"));
	}

	@Test
	@DisplayName("below the last row there is no setting, and the table's own tooltip applies (#886)")
	void belowTheLastRowTheTableTooltipApplies(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));
		JTable table = component(panel, "tblPluginSettings", JTable.class);
		Rectangle lastCell = table.getCellRect(table.getRowCount() - 1, 1, true);
		MouseEvent belowTheRows = new MouseEvent(table, MouseEvent.MOUSE_MOVED,
			System.currentTimeMillis(), 0, (int)lastCell.getCenterX(),
			(int)(lastCell.getMaxY() + lastCell.getHeight()), 0, false);

		assertEquals(TABLE_TOOLTIP, table.getToolTipText(belowTheRows));
	}

	@Test
	void showsTheDeclaredSettingsOfTheFirstPlugin(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		assertEquals(Map.of("first", "1", "second", "two"), panel.getShownValues());
		assertEquals("Test Plugin", panel.getSelectedContribution().getDisplayName());
	}

	@Test
	void applyingWritesWhatWasEdited(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		panel.setShownValue("second", "edited");
		button(panel, "btnApplyPluginSettings").doClick();

		assertEquals("edited",
			PluginSettingsStore
				.load(configurationDirectory, "test-plugin", new TestContribution().getDefaults())
				.get("second"),
			"what the user typed must be what the plugin reads, message was: "
				+ panel.getResultText());
	}

	@Test
	@DisplayName("the page shows the settings in the plugin's order with what was stored before, and a cleared value is stored as cleared")
	void showsWhatWasStoredInThePluginsOrder_andStoresAClearedValue(
		@TempDir File configurationDirectory) throws IOException
	{
		Map<String, String> defaults = new TestContribution().getDefaults();
		PluginSettingsStore.save(configurationDirectory, "test-plugin", defaults,
			Map.of("first", "1", "second", "stored before"));
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		assertEquals(List.of("first", "second"), List.copyOf(panel.getShownValues().keySet()));
		assertEquals("stored before", panel.getShownValues().get("second"));

		panel.setShownValue("first", "7");
		panel.setShownValue("second", "");
		button(panel, "btnApplyPluginSettings").doClick();

		assertEquals(Map.of("first", "7", "second", ""),
			PluginSettingsStore.load(configurationDirectory, "test-plugin", defaults));
	}

	@Test
	void resettingBringsTheDefaultsBack(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));
		panel.setShownValue("second", "edited");
		button(panel, "btnApplyPluginSettings").doClick();

		button(panel, "btnResetPluginSettings").doClick();

		assertEquals("two", panel.getShownValues().get("second"),
			"the table must show the defaults again");
		assertEquals("two",
			PluginSettingsStore
				.load(configurationDirectory, "test-plugin", new TestContribution().getDefaults())
				.get("second"),
			"the stored file must be gone");
	}

	@Test
	void withoutAnyContributionTheTabSaysSo(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory, List.of());

		assertNull(panel.getSelectedContribution());
		assertTrue(panel.getShownValues().isEmpty());
		assertEquals("no plugin brings its own settings", panel.getResultText());
		// pressing the buttons with nothing selected must not fail
		button(panel, "btnApplyPluginSettings").doClick();
		button(panel, "btnResetPluginSettings").doClick();
	}

	@Test
	void nullInsteadOfAListIsNotAnError(@TempDir File configurationDirectory)
	{
		assertNotNull(new PluginSettingsPanel(configurationDirectory, null));
	}

	@Test
	void aBrokenOrEmptyContributionIsLeftOut()
	{
		List<PluginSettingsContribution> usable = PluginSettingsPanel.usable(
			List.of(new BrokenContribution(), new EmptyContribution(), new TestContribution()));

		assertEquals(1, usable.size(),
			"only the contribution that declares settings and does not fail may be shown");
		assertEquals("test-plugin", usable.get(0).getPluginId());
	}

	@Test
	@DisplayName("a plugin whose settings need a class that is gone is left out instead of breaking the settings")
	void usable_leavesOutAPluginThatMissesAClass()
	{
		PluginSettingsContribution unfit = new TestContribution()
		{
			@Override
			public Map<String, String> getDefaults()
			{
				throw new NoClassDefFoundError("a/class/the/host/no/longer/has");
			}
		};

		assertEquals(List.of("test-plugin"),
			PluginSettingsPanel.usable(List.of(unfit, new TestContribution())).stream()
				.map(PluginSettingsContribution::getPluginId).toList());
	}

	@Test
	@DisplayName("a plugin that misses a class only for its name is left out as well, since the list shows the name")
	void usable_leavesOutAPluginThatCannotNameItself()
	{
		PluginSettingsContribution nameless = new TestContribution()
		{
			@Override
			public String getDisplayName()
			{
				throw new NoClassDefFoundError("a/class/the/host/no/longer/has");
			}
		};

		List<PluginSettingsContribution> usable = PluginSettingsPanel
			.usable(List.of(nameless, new TestContribution()));

		assertEquals(1, usable.size());
		assertNotSame(nameless, usable.get(0));
	}

	@Test
	void noContributionsAtAllIsNotAnError()
	{
		assertTrue(PluginSettingsPanel.usable(null).isEmpty());
		assertTrue(PluginSettingsPanel.usable(List.of()).isEmpty());
	}

	@Test
	void thePluginIdIsTheDisplayNameWhenNoneIsGiven()
	{
		assertEquals("empty-plugin", new EmptyContribution().getDisplayName());
		assertNull(new EmptyContribution().getDescription("first"),
			"a plugin need not explain its settings");
	}

	private static JComponent componentNamed(JComponent component, String name)
	{
		if (name.equals(component.getName()))
		{
			return component;
		}
		for (java.awt.Component child : component.getComponents())
		{
			if (child instanceof JComponent childComponent)
			{
				JComponent found = componentNamed(childComponent, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static void assertHasTooltip(JComponent component, String fieldName)
	{
		String tooltip = component.getToolTipText();
		assertTrue(tooltip != null && !tooltip.isBlank(), fieldName + " must have a tooltip");
	}

	/**
	 * Only the value column is editable, and "Reset to defaults" deletes the stored settings file -
	 * neither is obvious from the table or the button label alone (#163)
	 */
	@Test
	void theTableAndBothButtonsExplainThemselvesWithATooltip(@TempDir File configurationDirectory)
	{
		PluginSettingsPanel panel = new PluginSettingsPanel(configurationDirectory,
			List.of(new TestContribution()));

		assertHasTooltip(componentNamed(panel, "tblPluginSettings"), "settings table");
		assertHasTooltip(button(panel, "btnApplyPluginSettings"), "apply button");
		assertHasTooltip(button(panel, "btnResetPluginSettings"), "reset button");
	}
}
