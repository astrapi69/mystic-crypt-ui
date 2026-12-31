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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.util.Objects;

/**
 * One sentence a plugin says without being asked, with the one thing the user can do about it. The
 * host shows it as it is written, without markup.
 *
 * @param text
 *            the sentence, in the user's language
 * @param actionName
 *            the text of the button that runs the action
 * @param action
 *            what the button does, run on the event dispatch thread; to open a tool window for
 *            example
 */
public record PluginNotice(String text, String actionName, Runnable action) {

	/**
	 * A notice
	 *
	 * @throws IllegalArgumentException
	 *             when the sentence or the text of the button is blank
	 */
	public PluginNotice {
		Objects.requireNonNull(action, "action");
		if (text.isBlank() || actionName.isBlank())
		{
			throw new IllegalArgumentException("a notice needs a sentence and a button");
		}
	}
}
