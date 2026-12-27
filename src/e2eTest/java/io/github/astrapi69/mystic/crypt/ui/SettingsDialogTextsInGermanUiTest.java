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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;

import org.assertj.swing.driver.BasicJComboBoxCellReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pf4j.DefaultPluginManager;

import io.github.astrapi69.mystic.crypt.action.NewSettingsFrameAction;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;
import io.github.astrapi69.mystic.crypt.settings.SettingsPanel;

/**
 * The settings dialog in a German run: its title, its tab titles, the buttons and column headers of
 * the plugin tabs and the labels of the general tab. The suite forks a JVM per class, so the
 * default locale set below is in place before the message bundle is first read (#150).
 */
class SettingsDialogTextsInGermanUiTest
{

	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	private static List<Component> allOf(Container container)
	{
		List<Component> all = new ArrayList<>();
		for (Component component : container.getComponents())
		{
			all.add(component);
			if (component instanceof Container child)
			{
				all.addAll(allOf(child));
			}
		}
		return all;
	}

	private static SettingsPanel panel(File directory)
	{
		return new SettingsPanel(new MysticCryptSettings(),
			new DefaultPluginManager(directory.toPath()), () -> {
			}, directory, true);
	}

	private static Map<String, String> namedButtonTexts(SettingsPanel panel, String... names)
	{
		Map<String, AbstractButton> byName = new LinkedHashMap<>();
		for (Component component : allOf(panel))
		{
			if (component instanceof AbstractButton button && button.getName() != null)
			{
				byName.put(button.getName(), button);
			}
		}
		Map<String, String> texts = new LinkedHashMap<>();
		for (String name : names)
		{
			texts.put(name, byName.get(name).getText());
		}
		return texts;
	}

	@Test
	void theDialogTitle_isShownInGerman()
	{
		assertEquals("Einstellungen", NewSettingsFrameAction.dialogTitle());
	}

	@Test
	void theTabTitles_areShownInGerman(@TempDir File directory)
	{
		JTabbedPane tabs = (JTabbedPane)panel(directory).getComponent(0);

		assertEquals(List.of("Plugins", "Plugin-Einstellungen", "Allgemein"),
			List.of(tabs.getTitleAt(0), tabs.getTitleAt(1), tabs.getTitleAt(2)));
	}

	@Test
	void theButtonsAndTheCheckBox_areShownInGerman(@TempDir File directory)
	{
		Map<String, String> texts = namedButtonTexts(panel(directory), "btnEnablePlugin",
			"btnDisablePlugin", "btnInstallPlugin", "btnOpenPluginsFolder", "btnRefreshPlugins",
			"btnApplyPluginSettings", "btnResetPluginSettings", "chkTooltipsEnabled");

		assertEquals(
			Map.of("btnEnablePlugin", "Aktivieren", "btnDisablePlugin", "Deaktivieren",
				"btnInstallPlugin", "Aus Zip installieren...", "btnOpenPluginsFolder",
				"Plugin-Ordner öffnen", "btnRefreshPlugins", "Aktualisieren",
				"btnApplyPluginSettings", "Übernehmen", "btnResetPluginSettings",
				"Auf Standardwerte zurücksetzen", "chkTooltipsEnabled", "Tooltips anzeigen"),
			texts);
	}

	@Test
	void theColumnHeadersOfThePluginTables_areShownInGerman(@TempDir File directory)
	{
		List<String> headers = new ArrayList<>();
		for (Component component : allOf(panel(directory)))
		{
			if (component instanceof JTable table)
			{
				for (int column = 0; column < table.getColumnCount(); column++)
				{
					headers.add(table.getColumnName(column));
				}
			}
		}

		assertEquals(List.of("Plugin", "Version", "Status", "Vertrauen", "Einstellung", "Wert"),
			headers);
	}

	@Test
	void theLabelsOfTheGeneralTab_areShownInGerman(@TempDir File directory)
	{
		List<String> labels = new ArrayList<>();
		for (Component component : allOf(panel(directory)))
		{
			if (component instanceof JLabel label && label.getName() == null
				&& label.getText() != null && !label.getText().isBlank())
			{
				labels.add(label.getText());
			}
		}

		assertEquals(List.of("Erscheinungsbild:", "Sprache (gilt ab dem nächsten Start):",
			"Ansicht:", "Tooltips:", "Beim Sperren speichern:", "Schlüsseldatei merken:",
			"Nach Leerlauf-Minuten sperren (0 = aus):",
			"Gesperrte Datenbank nach Minuten schließen (0 = aus):",
			"Kopiertes Passwort nach Sekunden löschen (0 = aus):"), labels);
	}

	@Test
	@DisplayName("each language stands in its own words, so whoever does not read German finds the way back")
	void theLanguages_areNamedInTheirOwnWords(@TempDir File directory)
	{
		assertEquals(List.of("Systemsprache", "English", "Deutsch"),
			shownChoices(directory, "cmbLanguage"));
	}

	@Test
	void theViews_areShownInGerman(@TempDir File directory)
	{
		assertEquals(List.of("Desktop mit Fenstern", "Eine Fläche"),
			shownChoices(directory, "cmbViewMode"));
	}

	/** What the combo box of the given name shows, entry by entry */
	private static List<String> shownChoices(final File directory, final String name)
	{
		JComboBox<?> choices = allOf(panel(directory)).stream()
			.filter(component -> name.equals(component.getName())).map(JComboBox.class::cast)
			.findFirst().orElseThrow();
		BasicJComboBoxCellReader shown = new BasicJComboBoxCellReader();
		return IntStream.range(0, choices.getItemCount())
			.mapToObj(index -> shown.valueAt(choices, index)).toList();
	}
}
