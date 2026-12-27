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

import javax.swing.JOptionPane;

/**
 * The dialogs in which both obfuscation windows say why a rule was not added
 */
public final class RuleRefusal
{

	private RuleRefusal()
	{
	}

	/**
	 * The original character is not filled in
	 *
	 * @param window
	 *            the window whose rule is refused
	 */
	public static void originalIsMissing(final Component window)
	{
		say(window,
			ObfuscationMessages.getString("obfuscation.rule.refused.no.original.title",
				"Original character is empty"),
			ObfuscationMessages.getString("obfuscation.rule.refused.no.original",
				"Please choose a value for the original character"));
	}

	/**
	 * The character it is replaced with is not filled in
	 *
	 * @param window
	 *            the window whose rule is refused
	 */
	public static void replacementIsMissing(final Component window)
	{
		say(window,
			ObfuscationMessages.getString("obfuscation.rule.refused.no.replacement.title",
				"Replace with character is empty"),
			ObfuscationMessages.getString("obfuscation.rule.refused.no.replacement",
				"Please choose a value for the replace with character"));
	}

	/**
	 * There is a rule for the original character already
	 *
	 * @param window
	 *            the window whose rule is refused
	 */
	public static void originalIsInUse(final Component window)
	{
		say(window, ObfuscationMessages.getString("obfuscation.rule.refused.original.in.use.title",
			"Original character already exists"), chooseAnother());
	}

	/**
	 * Another rule replaces with the same character already
	 *
	 * @param window
	 *            the window whose rule is refused
	 */
	public static void replacementIsInUse(final Component window)
	{
		say(window,
			ObfuscationMessages.getString("obfuscation.rule.refused.replacement.in.use.title",
				"Replace with character already exists"),
			chooseAnother());
	}

	private static String chooseAnother()
	{
		return ObfuscationMessages.getString("obfuscation.rule.refused.in.use",
			"Please choose a character that is not in use. <br><br> <p>Disentangle process can not be executed if same characters exists");
	}

	/** The texts are the plugin's own and carry markup, so they are shown as HTML */
	private static void say(final Component window, final String title, final String text)
	{
		JOptionPane.showMessageDialog(window,
			"<html><body width='350'><h2>" + title + "</h2><p> " + text, title,
			JOptionPane.WARNING_MESSAGE);
	}
}
