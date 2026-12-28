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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.izforge.izpack.installer.bootstrap.Installer;

/**
 * The class the installer jar starts with. It hands the arguments to IzPack's own {@link Installer}
 * and names the language when nobody is there to choose one.
 * <p>
 * The installer holds two languages, and IzPack 5.2.7 then asks for one on standard input, also
 * when it runs with an options file: an installation started by a script waited for an answer.
 * IzPack has no setting against it, its variable {@code DEFAULT_ISO3_LANG} only preselects the
 * answer. An installation somebody follows, in the windows or with {@code -console}, still asks.
 * <p>
 * Compiled for Java 8, like IzPack, so that an old Java still gets IzPack's own message about the
 * version the application needs.
 */
public final class InstallerStart
{

	/** The language of an unattended installation that names none, as IzPack's iso3 code */
	static final String DEFAULT_LANGUAGE = "eng";

	private static final String LANGUAGE_OPTION = "-language";

	/** The options of IzPack that install from given values instead of asking for them */
	private static final List<String> UNATTENDED_OPTIONS = Arrays.asList("-options",
		"-options-system", "-options-auto");

	private InstallerStart()
	{
	}

	/**
	 * Starts the installer
	 *
	 * @param args
	 *            the arguments of the command line, as IzPack knows them
	 */
	public static void main(final String[] args)
	{
		Installer.main(withLanguage(args));
	}

	/**
	 * The arguments with {@value #DEFAULT_LANGUAGE} as the language, when they ask for an
	 * unattended installation and name no language themselves; otherwise the arguments as they are
	 *
	 * @param args
	 *            the arguments of the command line
	 * @return the arguments for IzPack
	 */
	static String[] withLanguage(final String[] args)
	{
		if (!namesOneOf(args, UNATTENDED_OPTIONS)
			|| namesOneOf(args, Collections.singletonList(LANGUAGE_OPTION)))
		{
			return args;
		}
		String[] argsWithLanguage = Arrays.copyOf(args, args.length + 2);
		argsWithLanguage[args.length] = LANGUAGE_OPTION;
		argsWithLanguage[args.length + 1] = DEFAULT_LANGUAGE;
		return argsWithLanguage;
	}

	/** IzPack trims an option and ignores its case, so the comparison does too */
	private static boolean namesOneOf(final String[] args, final List<String> options)
	{
		return Arrays.stream(args).map(arg -> arg.trim().toLowerCase(Locale.ROOT))
			.anyMatch(options::contains);
	}
}
