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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import java.awt.Component;
import java.util.Map;

import javax.swing.JOptionPane;

/**
 * Why Obfuscate and Disentangle refuse an empty rule table in both windows (#891): the library
 * refuses it with an exception or hands the text back unchanged, so without this the click does
 * nothing or looks as if it had worked
 */
public final class EmptyRuleTable
{

	private EmptyRuleTable()
	{
	}

	/**
	 * What is said about the given rules
	 *
	 * @param rules
	 *            the rules of the window's table, null counts as none
	 * @return the message, or null when there is a rule
	 */
	static String warning(final Map<Character, ?> rules)
	{
		if (rules != null && !rules.isEmpty())
		{
			return null;
		}
		return ObfuscationMessages.getString("obfuscation.simple.dialog.empty.rules.message",
			"The rule table is empty. Add at least one rule (a character and its replacement) "
				+ "with the Add button, then obfuscate or disentangle.");
	}

	/**
	 * Says that there is no rule, if there is none
	 *
	 * @param window
	 *            the window whose button was pressed
	 * @param rules
	 *            the rules of its table
	 * @return whether there is none, so that the text is left alone
	 */
	public static boolean isRefused(final Component window, final Map<Character, ?> rules)
	{
		final String warning = warning(rules);
		if (warning == null)
		{
			return false;
		}
		final String title = ObfuscationMessages
			.getString("obfuscation.simple.dialog.empty.rules.title", "No obfuscation rules");
		JOptionPane.showMessageDialog(window,
			"<html><body width='350'><h2>" + title + "</h2><p>" + warning, title,
			JOptionPane.WARNING_MESSAGE);
		return true;
	}
}
