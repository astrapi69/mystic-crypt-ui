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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.File;
import java.util.Arrays;
import java.util.List;

import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.github.lgooddatepicker.components.CalendarPanel;
import com.github.lgooddatepicker.components.DatePickerSettings;
import com.github.lgooddatepicker.components.DatePickerSettings.DateArea;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;

/**
 * The calendar of the "Expires" field in the dialog "Edit Crypt Entry", in every look the
 * application offers.
 * <p>
 * A screenshot of the running application (run 50328400233, 2026-12-18) shows it as a light grey
 * panel inside the dark dialog of FlatLaf Dark. The calendar is LGoodDatePicker's
 * {@code CalendarPanel}, whose areas have colours of their own ({@code DateArea}), fixed at
 * {@code new Color(240, 240, 240)} and white and not taken from the look.
 * <p>
 * The property: the calendar's background is the dialog's, and the text of each area of the
 * calendar has a contrast ratio of at least 4.5:1 against its background (WCAG 2.1, success
 * criterion 1.4.3, relative luminance as defined there,
 * https://www.w3.org/TR/WCAG21/#contrast-minimum). Before the fix the calendar was {@code f0f0f0}
 * in every look, against a dialog of {@code 3c3f41} in FlatLaf Dark and Darcula (run 50332470739);
 * its own pairs were 10.89:1 or better.
 * <p>
 * A look is applied the way a user gets it: written into the settings of a throwaway home and
 * picked up by a fresh start of the application, one start per look.
 */
class EntryCalendarFollowsLookUiTest extends AbstractUiTest
{

	private static final String[] PAIR_NAMES = { "normal dates", "weekdays", "month and year",
			"today", "clear", "navigation buttons" };

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** WCAG 2.1, success criterion 1.4.3: the minimum contrast of normal text */
	private static final double MINIMUM_CONTRAST = 4.5;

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

	@ParameterizedTest(name = "in the look {0} the calendar of Expires has the dialog's background and readable text")
	@MethodSource("looks")
	void theCalendar_followsTheLook_inEveryLook(final String look) throws Exception
	{
		File configurationDirectory = new File(tempHome, ".config/mystic-crypt-ui");
		MysticCryptSettings settings = MysticCryptSettings.load(configurationDirectory);
		settings.setLookAndFeel(look);
		settings.save(configurationDirectory);
		GuiActionRunner.execute(() -> UIManager.setLookAndFeel(new MetalLookAndFeel()));
		File databaseFile = new File(tempHome, "entry-calendar.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, "Mail Account", "mail-user", TestPasswords.throwaway());
		application.selectEntryRowByTitle(frame, "Mail Account");
		DialogFixture dialog = application.openTheEditDialogAndType(frame, "Mail Account");

		CalendarPanel calendar = dialog.robot().finder().findByType(dialog.target(),
			CalendarPanel.class, true);
		String[] measured = new String[1];
		double[] ratios = new double[6];
		Color[] colours = GuiActionRunner.execute(() -> measure(calendar, measured, ratios));
		String active = GuiActionRunner.execute(() -> UIManager.getLookAndFeel().getName());
		System.out.println(
			"MEASURED calendar, look " + look + " (active: " + active + "): calendar background "
				+ hex(colours[0]) + ", dialog background " + hex(colours[1]) + ", " + measured[0]);
		dialog.button(JButtonMatcher.withText("Cancel")).click();

		assertEquals(colours[1], colours[0], "the calendar's background is not the dialog's in "
			+ look + " (active: " + active + ")");
		for (int pair = 0; pair < ratios.length; pair++)
		{
			assertTrue(ratios[pair] >= MINIMUM_CONTRAST,
				"in the look " + look + " (active: " + active + ") the calendar's pair "
					+ PAIR_NAMES[pair] + " has a contrast of " + ratios[pair] + ":1");
		}
	}

	/** The calendar's and its surrounding's background, and the contrast of the text pairs */
	private static Color[] measure(final CalendarPanel calendar, final String[] pairs,
		final double[] ratios)
	{
		DatePickerSettings pickerSettings = calendar.getSettings();
		Color[][] colourPairs = {
				{ pickerSettings.getColor(DateArea.CalendarTextNormalDates),
						pickerSettings.getColor(DateArea.CalendarBackgroundNormalDates) },
				{ pickerSettings.getColor(DateArea.CalendarTextWeekdays),
						pickerSettings.getColorBackgroundWeekdayLabels() },
				{ pickerSettings.getColor(DateArea.TextMonthAndYearMenuLabels),
						pickerSettings.getColor(DateArea.BackgroundMonthAndYearMenuLabels) },
				{ pickerSettings.getColor(DateArea.TextTodayLabel),
						pickerSettings.getColor(DateArea.BackgroundTodayLabel) },
				{ pickerSettings.getColor(DateArea.TextClearLabel),
						pickerSettings.getColor(DateArea.BackgroundClearLabel) },
				{ pickerSettings.getColor(DateArea.TextMonthAndYearNavigationButtons),
						pickerSettings
							.getColor(DateArea.BackgroundMonthAndYearNavigationButtons) } };
		StringBuilder described = new StringBuilder();
		for (int pair = 0; pair < colourPairs.length; pair++)
		{
			ratios[pair] = contrastRatio(colourPairs[pair][0], colourPairs[pair][1]);
			described.append(pair == 0 ? "" : ", ").append(PAIR_NAMES[pair]).append(' ')
				.append(ratio(colourPairs[pair][0], colourPairs[pair][1]));
		}
		pairs[0] = described.toString();
		return new Color[] { calendar.getBackground(), calendar.getParent().getBackground() };
	}

	private static String ratio(final Color text, final Color background)
	{
		return String.format("%.2f:1", contrastRatio(text, background));
	}

	private static String hex(final Color colour)
	{
		return String.format("%06x", colour.getRGB() & 0xFFFFFF);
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
}
