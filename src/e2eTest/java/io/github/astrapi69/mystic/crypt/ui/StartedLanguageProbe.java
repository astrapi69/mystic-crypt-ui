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

import java.awt.Dialog;
import java.awt.EventQueue;
import java.awt.Window;
import java.util.stream.Stream;

import javax.swing.UIManager;

import io.github.astrapi69.mystic.crypt.StartMysticCryptApplication;
import io.github.astrapi69.mystic.crypt.StartupSignal;

/**
 * What a test starts in a JVM of its own to learn which language the application speaks at start:
 * it runs {@code StartMysticCryptApplication.main}, waits for the sign-in dialog, the first window,
 * and prints its title and Swing's own text of a Cancel button. A JVM of its own, since the texts
 * are read once per JVM and the language is chosen before the first of them. The signal must be
 * switched on with {@code -Dmystic.crypt.ui.startup.signal=true}
 */
public final class StartedLanguageProbe
{

	/** The prefix of the one line the probe prints on standard output */
	public static final String OUTPUT_PREFIX = "TEXTS=";

	private StartedLanguageProbe()
	{
	}

	public static void main(final String[] args) throws Exception
	{
		Thread application = new Thread(() -> StartMysticCryptApplication.main(new String[0]),
			"probe-start");
		application.setDaemon(true);
		application.start();
		StartedLookAndFeelProbe.awaitCount("the sign-in dialog", StartupSignal::signInDialogsShown);
		EventQueue.invokeAndWait(() -> System.out.println(OUTPUT_PREFIX + titleOfTheDialog() + " / "
			+ UIManager.getString("OptionPane.cancelButtonText")));
		System.out.flush();
		System.exit(0);
	}

	private static String titleOfTheDialog()
	{
		return Stream.of(Window.getWindows()).filter(Window::isShowing)
			.filter(Dialog.class::isInstance).map(window -> ((Dialog)window).getTitle()).findFirst()
			.orElse("no dialog");
	}
}
