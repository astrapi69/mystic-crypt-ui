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

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.time.LocalDate;

import javax.swing.JCheckBox;
import javax.swing.JLabel;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

import com.github.lgooddatepicker.components.CalendarPanel;

/**
 * Reusable steps for the expiry of an entry, which the dialogs "New Crypt Entry" and "Edit Crypt
 * Entry" both offer: the "Expires" checkbox and the calendar next to it
 */
final class ExpirySteps
{

	/** What {@link #shown()} says while "Expires" is not ticked */
	static final String NEVER = "never";

	private final Robot robot;
	private final JCheckBox expires;
	private final CalendarPanel calendar;

	ExpirySteps(Robot robot, DialogFixture dialog)
	{
		this.robot = robot;
		this.expires = dialog.checkBox("cbxExpirable").target();
		this.calendar = robot.finder().findByType(dialog.target(), CalendarPanel.class, true);
	}

	/**
	 * Ticks "Expires", goes to the next month and clicks a day of it, as a user picks a date. The
	 * next month, so that the day is never the one the calendar offers by itself
	 *
	 * @param dayOfMonth
	 *            the day to click, one that every month has
	 * @return the date that was clicked
	 */
	LocalDate chooseADayOfTheNextMonth(int dayOfMonth)
	{
		LocalDate chosen = GuiActionRunner.execute(() -> {
			if (!expires.isSelected())
			{
				expires.doClick();
			}
			calendar.getNextMonthButton().doClick();
			LocalDate day = calendar.getDisplayedYearMonth().atDay(dayOfMonth);
			click(dayLabel(calendar, String.valueOf(dayOfMonth)));
			return day;
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return chosen;
	}

	/**
	 * What the dialog shows as the entry's expiry
	 *
	 * @return the date marked in the calendar, or {@link #NEVER} while "Expires" is not ticked
	 */
	String shown()
	{
		return GuiActionRunner.execute(
			() -> expires.isSelected() ? String.valueOf(calendar.getSelectedDate()) : NEVER);
	}

	private static void click(JLabel day)
	{
		if (!day.isEnabled() || !day.isShowing())
		{
			throw new IllegalStateException(
				"the day '" + day.getText() + "' of the calendar cannot be clicked: enabled "
					+ day.isEnabled() + ", showing " + day.isShowing());
		}
		// the calendar takes a day when the button is released over it, not when it goes down
		for (int event : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED })
		{
			day.dispatchEvent(new MouseEvent(day, event, System.currentTimeMillis(), 0,
				day.getWidth() / 2, day.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
		}
	}

	/** The label of a day; the number of a week can read the same but listens to no mouse */
	private static JLabel dayLabel(Container container, String text)
	{
		JLabel found = findDayLabel(container, text);
		if (found == null)
		{
			throw new IllegalStateException("the calendar shows no day '" + text + "'");
		}
		return found;
	}

	private static JLabel findDayLabel(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel label && text.equals(label.getText())
				&& label.getMouseListeners().length > 0)
			{
				return label;
			}
			JLabel inside = child instanceof Container inner ? findDayLabel(inner, text) : null;
			if (inside != null)
			{
				return inside;
			}
		}
		return null;
	}
}
