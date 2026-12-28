/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.installer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The language of an installation nobody follows. That the installer jar starts with
 * {@link InstallerStart} and ends without a question is shown by the release smoke, which installs
 * with an options file and names no language
 */
class InstallerStartTest
{

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "-options install.options", "-options-system",
			"-options-auto install.options", "-OPTIONS install.options",
			"-logfile install.log -options install.options" })
	@DisplayName("an unattended installation that names no language is given English")
	void withLanguage_addsEnglish_whenAnUnattendedInstallationNamesNone(final String commandLine)
	{
		assertArrayEquals((commandLine + " -language eng").split(" "),
			InstallerStart.withLanguage(commandLine.split(" ")));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "-options install.options -language deu",
			"-language deu -options install.options", "-Language eng -options-system" })
	@DisplayName("the language somebody names stays the only one")
	void withLanguage_changesNothing_whenALanguageIsNamed(final String commandLine)
	{
		assertArrayEquals(commandLine.split(" "),
			InstallerStart.withLanguage(commandLine.split(" ")));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "-console", "-options-template install.options", "record.xml",
			"-auto record.xml", "--version" })
	@DisplayName("a console installation, a template, a record and the version stay as they are")
	void withLanguage_changesNothing_whenNoOptionsAreGiven(final String commandLine)
	{
		assertArrayEquals(commandLine.split(" "),
			InstallerStart.withLanguage(commandLine.split(" ")));
	}

	@Test
	@DisplayName("a start without arguments, as by a double click, still opens the language selection")
	void withLanguage_changesNothing_whenThereIsNoArgument()
	{
		assertArrayEquals(new String[0], InstallerStart.withLanguage(new String[0]));
	}
}
