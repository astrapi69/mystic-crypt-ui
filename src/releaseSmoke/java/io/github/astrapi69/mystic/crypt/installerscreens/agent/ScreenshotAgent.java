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
package io.github.astrapi69.mystic.crypt.installerscreens.agent;

import java.awt.AWTException;
import java.io.IOException;
import java.nio.file.Path;

/**
 * The java agent of the installer screenshot run: it starts in the installer's own JVM and walks
 * the installer's pages in a thread of its own, taking a screenshot of each. It needs no library,
 * only AWT and Swing, and nothing of the application.
 *
 * <p>
 * It reads these system properties, which the run's test sets for the installer's JVM:
 * {@value #PLAN_PROPERTY} (the file with the screenshot file names, one per line, in the order of
 * the pages), {@value #OUT_PROPERTY} (the directory the PNGs and the report go to) and
 * {@value #TARGET_PROPERTY} (the directory to install into, which does not exist yet) and,
 * optionally, {@value #LANGUAGE_PROPERTY} (the language to select in the language dialog).
 */
public final class ScreenshotAgent
{

	/** The file that lists the screenshots to take, one file name per line. */
	public static final String PLAN_PROPERTY = "installer.screens.plan";

	/** The directory the screenshots and the report are written to. */
	public static final String OUT_PROPERTY = "installer.screens.out";

	/** The directory the installer is told to install into. */
	public static final String TARGET_PROPERTY = "installer.screens.target";

	/**
	 * The language to walk the installer in, {@code eng} (the default, the language the dialog
	 * preselects) or {@code deu}.
	 */
	public static final String LANGUAGE_PROPERTY = "installer.screens.language";

	private ScreenshotAgent()
	{
	}

	/**
	 * Called by the JVM before the installer's {@code main}
	 *
	 * @param arguments
	 *            unused
	 * @throws IOException
	 *             if the plan cannot be read
	 * @throws AWTException
	 *             if no screen can be captured
	 */
	public static void premain(final String arguments) throws IOException, AWTException
	{
		Path plan = Path.of(required(PLAN_PROPERTY));
		Path out = Path.of(required(OUT_PROPERTY));
		String target = required(TARGET_PROPERTY);
		ScreenLanguage language = ScreenLanguage
			.of(System.getProperty(LANGUAGE_PROPERTY, "eng").strip());
		ScreenWalk walk = new ScreenWalk(ScreenWalk.readPlan(plan), out, target, language);
		Thread walker = new Thread(walk::run, "installer-screenshots");
		walker.setDaemon(true);
		walker.start();
	}

	private static String required(final String property)
	{
		String value = System.getProperty(property, "");
		if (value.isBlank())
		{
			throw new IllegalStateException("the installer screenshot agent needs -D" + property);
		}
		return value;
	}
}
