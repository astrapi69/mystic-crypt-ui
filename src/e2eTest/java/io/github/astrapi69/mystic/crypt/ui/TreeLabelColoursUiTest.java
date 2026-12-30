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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;

/**
 * What colour the database tree draws its node labels in, in every look the application offers.
 * <p>
 * Screenshots of the running application (run 50328400233, 2026-12-18) show the selected node in
 * blue and the others in black whatever the look: unreadable on the dark backgrounds of FlatLaf
 * Dark and Darcula. The renderer of the swing-renderer library returned {@code Color.blue} and
 * {@code Color.black} up to 3.3; since 3.4 it takes the colours of the look (#1429).
 * <p>
 * The property: the text of a selected and of an unselected node has a contrast ratio of at least
 * 4.5:1 against the background it is painted on (WCAG 2.1, success criterion 1.4.3, relative
 * luminance as defined there, https://www.w3.org/TR/WCAG21/#contrast-minimum). Before the fix the
 * ratios were 1.46 to 2.32 in FlatLaf Dark, Darcula, Light, IntelliJ and Nimbus (run 50332129379).
 * <p>
 * A look is applied the way a user gets it: written into the settings of a throwaway home and
 * picked up by a fresh start of the application, one start per look.
 */
class TreeLabelColoursUiTest extends AbstractUiTest
{

	/** WCAG 2.1, success criterion 1.4.3: the minimum contrast of normal text */
	private static final double MINIMUM_CONTRAST = 4.5;

	/**
	 * The looks whose OWN colours for a selected node fall short of 4.5:1, and the minimum held for
	 * them instead: FlatLaf Dark and FlatLaf Darcula define {@code Tree.selectionForeground} as
	 * {@code eeeeee} on a selection of {@code 4b6eaf}, which is 4.36:1 (run 50339212175). The
	 * renderer uses the look's colours, so this is the look's own ratio; before the fix it was
	 * 1.70:1. Held at 4.3 so that the exclusion cannot hide a drop back towards the fixed blue.
	 */
	private static final Map<String, Double> OWN_SELECTED_MINIMUM = Map.of("FlatLaf Dark", 4.3,
		"FlatLaf Darcula", 4.3);

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/**
	 * The names of the looks the application offers except GTK+, in which the sign-in's OK button
	 * stays disabled on the runner's display (run 50324567908 of 2026-12-18), so no database is
	 * ever open to measure
	 */
	static List<String> looks()
	{
		FlatLafTheme.installAll();
		return Arrays.stream(UIManager.getInstalledLookAndFeels())
			.map(UIManager.LookAndFeelInfo::getName).filter(name -> !name.startsWith("GTK"))
			.toList();
	}

	@ParameterizedTest(name = "in the look {0} the tree labels are readable")
	@MethodSource("looks")
	void theTreeLabels_haveAContrastOfAtLeastFourAndAHalf_inEveryLook(final String look)
		throws Exception
	{
		File configurationDirectory = new File(tempHome, ".config/mystic-crypt-ui");
		MysticCryptSettings settings = MysticCryptSettings.load(configurationDirectory);
		settings.setLookAndFeel(look);
		settings.save(configurationDirectory);
		GuiActionRunner.execute(() -> UIManager.setLookAndFeel(new MetalLookAndFeel()));
		File databaseFile = new File(tempHome, "tree-label-colours.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);

		JTree tree = frame.tree().target();
		Color[] measured = GuiActionRunner.execute(() -> measure(tree));
		Color selectedText = measured[0];
		Color selectedBackground = measured[1];
		Color plainText = measured[2];
		Color plainBackground = measured[3];
		String active = GuiActionRunner.execute(() -> UIManager.getLookAndFeel().getName());
		System.out.println("MEASURED tree labels, look " + look + " (active: " + active
			+ "): selected " + describe(selectedText, selectedBackground) + ", not selected "
			+ describe(plainText, plainBackground));

		assertNotNull(selectedBackground, "no selection background found in " + look);
		double selectedRatio = contrastRatio(selectedText, selectedBackground);
		double plainRatio = contrastRatio(plainText, plainBackground);
		assertTrue(selectedRatio >= OWN_SELECTED_MINIMUM.getOrDefault(look, MINIMUM_CONTRAST),
			"in the look " + look + " (active: " + active
				+ ") the selected node's text has a contrast of " + selectedRatio + ":1");
		assertTrue(plainRatio >= MINIMUM_CONTRAST, "in the look " + look + " (active: " + active
			+ ") the other nodes' text has a contrast of " + plainRatio + ":1");
	}

	/** The text and background colours of the first node, selected and not selected */
	private static Color[] measure(final JTree tree)
	{
		Object node = tree.getPathForRow(0).getLastPathComponent();
		Component selected = tree.getCellRenderer().getTreeCellRendererComponent(tree, node, true,
			false, true, 0, true);
		Color selectedText = selected.getForeground();
		Color selectedBackground = firstColour("Tree.selectionBackground",
			"nimbusSelectionBackground", "textHighlight");
		Component plain = tree.getCellRenderer().getTreeCellRendererComponent(tree, node, false,
			false, true, 0, false);
		return new Color[] { selectedText, selectedBackground, plain.getForeground(),
				tree.getBackground() };
	}

	private static Color firstColour(final String... keys)
	{
		for (String key : keys)
		{
			Color colour = UIManager.getColor(key);
			if (colour != null)
			{
				return colour;
			}
		}
		return null;
	}

	/** The WCAG 2.1 contrast ratio of two colours, 1 to 21 */
	static double contrastRatio(final Color first, final Color second)
	{
		double firstLuminance = relativeLuminance(first);
		double secondLuminance = relativeLuminance(second);
		double lighter = Math.max(firstLuminance, secondLuminance);
		double darker = Math.min(firstLuminance, secondLuminance);
		return (lighter + 0.05) / (darker + 0.05);
	}

	/** The relative luminance of WCAG 2.1, https://www.w3.org/TR/WCAG21/#dfn-relative-luminance */
	private static double relativeLuminance(final Color colour)
	{
		return 0.2126 * linear(colour.getRed()) + 0.7152 * linear(colour.getGreen())
			+ 0.0722 * linear(colour.getBlue());
	}

	private static double linear(final int channel)
	{
		double srgb = channel / 255.0;
		return srgb <= 0.03928 ? srgb / 12.92 : Math.pow((srgb + 0.055) / 1.055, 2.4);
	}

	private static String describe(final Color text, final Color background)
	{
		if (text == null || background == null)
		{
			return "text " + text + " on " + background;
		}
		return String.format("text %06x on %06x = %.2f:1", text.getRGB() & 0xFFFFFF,
			background.getRGB() & 0xFFFFFF, contrastRatio(text, background));
	}
}
