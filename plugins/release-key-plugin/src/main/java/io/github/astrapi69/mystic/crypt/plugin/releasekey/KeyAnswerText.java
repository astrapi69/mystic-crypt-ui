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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * What the process that works with a key answered, as a window shows it
 */
final class KeyAnswerText
{

	/** The word the command line starts a reason with, which a window does not need */
	private static final String ERROR_PREFIX = "error: ";

	private KeyAnswerText()
	{
	}

	/**
	 * The words of the command line, safe to show, without the word a reason starts with
	 *
	 * @param text
	 *            what the command said
	 * @return the text to show
	 */
	static String printable(final String text)
	{
		return text.lines().map(
			line -> line.startsWith(ERROR_PREFIX) ? line.substring(ERROR_PREFIX.length()) : line)
			.map(PrintableText::neutralize).collect(Collectors.joining("\n"));
	}

	/**
	 * Why the process did not do what it was asked to do
	 *
	 * @param answer
	 *            an answer whose outcome is not {@link Outcome#DONE}
	 * @return the reason, safe to show, with a line for each note
	 */
	static String whyNot(final OpenPgpKeyMaintenanceAnswer answer)
	{
		String said = printable(answer.detail());
		return answer.outcome() == Outcome.NOT_HARDENED
			? String.format(ReleaseKeyMessages.getString("releasekey.key.not.hardened",
				"The process that works with the key is not protected as it has to be, so it was "
					+ "not given the passphrase: %s"),
				said)
			: withNotes(said, answer.notes());
	}

	/**
	 * What a failure has to say: its message, or the name of its type when it has none
	 *
	 * @param failure
	 *            what went wrong
	 * @return the reason, safe to show
	 */
	static String reasonOf(final Throwable failure)
	{
		return printable(failure.getMessage() == null
			? failure.getClass().getSimpleName()
			: failure.getMessage());
	}

	/**
	 * What is said about a GnuPG home that could not be read
	 *
	 * @param home
	 *            the GnuPG home
	 * @param failure
	 *            what went wrong
	 * @return the line, safe to show
	 */
	static String unreadable(final Path home, final Throwable failure)
	{
		return String.format(
			ReleaseKeyMessages.getString("releasekey.result.unreadable",
				"Could not read the GnuPG home %s: %s"),
			PrintableText.neutralize(home.toString()), reasonOf(failure));
	}

	/**
	 * The text with a line for each note below it
	 *
	 * @param text
	 *            the text
	 * @param notes
	 *            what the user should know beside it
	 * @return the lines
	 */
	static String withNotes(final String text, final List<String> notes)
	{
		String note = ReleaseKeyMessages.getString("releasekey.key.note", "Note: %s");
		return Stream
			.concat(Stream.of(text),
				notes.stream().map(KeyAnswerText::printable).map(note::formatted))
			.collect(Collectors.joining("\n"));
	}
}
