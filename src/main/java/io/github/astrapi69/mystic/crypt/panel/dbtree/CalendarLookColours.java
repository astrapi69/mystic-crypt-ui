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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import java.awt.Color;

import javax.swing.UIManager;

import com.github.lgooddatepicker.components.DatePickerSettings;
import com.github.lgooddatepicker.components.DatePickerSettings.DateArea;

/**
 * The settings of the calendar of the "Expires" field, with the colours of the look.
 * <p>
 * LGoodDatePicker's {@link DateArea} colours are fixed (a light grey, white, black, a light blue)
 * and not taken from the look, so the calendar stayed a light panel inside the dark dialog of
 * FlatLaf Dark and Darcula. Every area is set here from the {@link UIManager}, read when the
 * calendar is made.
 * <p>
 * The library is a third party's, not the family's, so the colours are set on this side.
 */
final class CalendarLookColours
{

	private CalendarLookColours()
	{
	}

	/**
	 * Makes the settings of a calendar whose colours are the look's
	 *
	 * @return settings with every colour area taken from the {@link UIManager}
	 */
	static DatePickerSettings newSettings()
	{
		DatePickerSettings settings = new DatePickerSettings();
		Color panel = colour(Color.lightGray, "Panel.background", "control");
		Color label = colour(Color.black, "Label.foreground", "textText");
		Color field = colour(Color.white, "TextField.background", "text");
		Color fieldText = colour(Color.black, "TextField.foreground", "textText");
		Color button = colour(panel, "Button.background", "control");
		Color buttonText = colour(label, "Button.foreground", "controlText");
		Color header = colour(panel, "TableHeader.background", "Table.background");
		Color headerText = colour(label, "TableHeader.foreground", "Table.foreground");
		Color selection = colour(Color.gray, "Table.selectionBackground", "textHighlight");
		Color selectionText = colour(Color.white, "Table.selectionForeground", "textHighlightText");
		settings.setColor(DateArea.BackgroundOverallCalendarPanel, panel);
		settings.setColor(DateArea.BackgroundMonthAndYearMenuLabels, panel);
		settings.setColor(DateArea.BackgroundTodayLabel, panel);
		settings.setColor(DateArea.BackgroundClearLabel, panel);
		settings.setColor(DateArea.TextMonthAndYearMenuLabels, label);
		settings.setColor(DateArea.TextTodayLabel, label);
		settings.setColor(DateArea.TextClearLabel, label);
		settings.setColor(DateArea.BackgroundMonthAndYearNavigationButtons, button);
		settings.setColor(DateArea.TextMonthAndYearNavigationButtons, buttonText);
		settings.setColor(DateArea.BackgroundCalendarPanelLabelsOnHover, selection);
		settings.setColor(DateArea.TextCalendarPanelLabelsOnHover, selectionText);
		settings.setColor(DateArea.BackgroundTopLeftLabelAboveWeekNumbers, header);
		settings.setColor(DateArea.CalendarBackgroundNormalDates, field);
		settings.setColor(DateArea.CalendarTextNormalDates, fieldText);
		settings.setColor(DateArea.CalendarBackgroundSelectedDate, selection);
		settings.setColor(DateArea.CalendarBorderSelectedDate, selectionText);
		settings.setColor(DateArea.CalendarBackgroundVetoedDates, panel);
		settings.setColor(DateArea.CalendarTextWeekdays, headerText);
		settings.setColor(DateArea.CalendarTextWeekNumbers, headerText);
		settings.setColorBackgroundWeekdayLabels(header, true);
		settings.setColorBackgroundWeekNumberLabels(header, true);
		return settings;
	}

	/**
	 * The first colour the look defines for one of the given keys
	 *
	 * @param fallback
	 *            the colour when the look defines none of the keys
	 * @param keys
	 *            the {@link UIManager} keys, in order of preference
	 * @return the colour of the look
	 */
	private static Color colour(final Color fallback, final String... keys)
	{
		for (String key : keys)
		{
			Color colour = UIManager.getColor(key);
			if (colour != null)
			{
				return colour;
			}
		}
		return fallback;
	}
}
