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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;

/**
 * Whether fluxbox, the window manager of the UI test display, manages a dialog, and the repair when
 * it does not (#962).
 * <p>
 * Measured in the failed runs of 2026-12-18 (50304314690, 50303747815): the dialog's X window stood
 * directly under the root, an empty fluxbox frame lay over it and took the click, and
 * {@code _NET_ACTIVE_WINDOW} named no window. A managed dialog's window is inside a frame and is
 * the active window. A window that is not managed goes back under the window manager when it is
 * hidden and mapped again (ICCCM 4.1.4, Withdrawn to Normal by mapping); the maintainer decided on
 * 2026-12-18 that the harness does that and counts each repair, so the rate stays visible.
 */
final class WindowManagement
{

	private static final AtomicInteger REPAIRS = new AtomicInteger();

	private static final Pattern ROOT = Pattern.compile("Root window id: (0x[0-9a-fA-F]+)");

	private static final Pattern PARENT = Pattern.compile("Parent window id: (0x[0-9a-fA-F]+)");

	private static final Pattern ACTIVE = Pattern.compile("# (0x[0-9a-fA-F]+)");

	private static final int FLUXBOX_LOG_LINES = 30;

	private WindowManagement()
	{
	}

	/**
	 * The number of repairs made in this JVM
	 *
	 * @return how often {@link #repair} hid and showed a dialog again
	 */
	static int repairs()
	{
		return REPAIRS.get();
	}

	/**
	 * Why each repair of this JVM was made: not kept yet (#962)
	 *
	 * @return an empty list
	 */
	static List<String> repairReasons()
	{
		return List.of();
	}

	/**
	 * Requires that the window manager manages a dialog that was repaired: does nothing yet (#962)
	 *
	 * @param title
	 *            the dialog's title
	 * @param repairedBecause
	 *            the reason of the repair
	 */
	static void requireManaged(final String title, final String repairedBecause)
	{
	}

	/**
	 * Tells whether the dialog needs the repair: its X window is directly under the root, or the
	 * window manager has no active window at all. A dialog under another modal dialog is not such a
	 * case: that dialog is the active window.
	 *
	 * @param title
	 *            the dialog's title, as its X window is named
	 * @return the reason, or null when the window manager manages the dialog
	 */
	static String unmanagedReason(final String title)
	{
		List<String> ids = idsNamed(title);
		if (ids.isEmpty())
		{
			return "no X window named '" + title + "'";
		}
		boolean inFrame = false;
		for (String id : ids)
		{
			String tree = XServerScene.output(List.of("xwininfo", "-id", id, "-tree"));
			Matcher root = ROOT.matcher(tree);
			Matcher parent = PARENT.matcher(tree);
			if (root.find() && parent.find() && !root.group(1).equals(parent.group(1)))
			{
				inFrame = true;
			}
		}
		if (!inFrame)
		{
			return "the X window of the dialog stands directly under the root, in no frame";
		}
		String active = XServerScene.output(List.of("xprop", "-root", "_NET_ACTIVE_WINDOW"));
		Matcher activeId = ACTIVE.matcher(active);
		if (activeId.find() && Long.decode(activeId.group(1)) == 0)
		{
			return "the window manager has no active window";
		}
		return null;
	}

	/**
	 * Hides the dialog and shows it again, counts the repair and writes it to the test output
	 *
	 * @param dialog
	 *            the dialog
	 * @param reason
	 *            what {@link #unmanagedReason} found
	 */
	static void repair(final java.awt.Dialog dialog, final String reason)
	{
		int count = REPAIRS.incrementAndGet();
		System.out.println(
			"[962 repair " + count + "] " + reason + "; the dialog is hidden and shown again");
		GuiActionRunner.execute(() -> dialog.setVisible(false));
		SwingUtilities.invokeLater(() -> dialog.setVisible(true));
	}

	/**
	 * What the diagnostics add: the dialog's window tree and the end of the window manager's log
	 *
	 * @param title
	 *            the dialog's title
	 * @return the text
	 */
	static String diagnostics(final String title)
	{
		StringBuilder text = new StringBuilder();
		for (String id : idsNamed(title))
		{
			text.append("$ xwininfo -id ").append(id).append(" -tree\n")
				.append(XServerScene.output(List.of("xwininfo", "-id", id, "-tree"))).append('\n');
		}
		return text.append("fluxbox.log (last ").append(FLUXBOX_LOG_LINES).append(" lines)\n")
			.append(fluxboxLogTail()).toString();
	}

	private static List<String> idsNamed(final String title)
	{
		String found = XServerScene
			.output(List.of("xdotool", "search", "--onlyvisible", "--name", "^" + title + "$"));
		List<String> ids = new ArrayList<>();
		for (String line : found.split("\\R"))
		{
			if (line.strip().matches("\\d+"))
			{
				ids.add(line.strip());
			}
		}
		return ids;
	}

	private static String fluxboxLogTail()
	{
		String tmp = System.getenv().getOrDefault("TMPDIR", "/tmp");
		try (Stream<Path> dirs = Files.list(Path.of(tmp)))
		{
			return dirs.filter(dir -> dir.getFileName().toString().startsWith("own-display."))
				.map(dir -> dir.resolve("fluxbox.log")).filter(Files::isRegularFile)
				.max(Comparator.comparingLong(log -> log.toFile().lastModified()))
				.map(WindowManagement::tail).orElse("no fluxbox.log under " + tmp);
		}
		catch (IOException unreadable)
		{
			return "could not read " + tmp + ": " + unreadable.getMessage();
		}
	}

	private static String tail(final Path log)
	{
		try
		{
			List<String> lines = Files.readAllLines(log);
			return String.join("\n",
				lines.subList(Math.max(0, lines.size() - FLUXBOX_LOG_LINES), lines.size()));
		}
		catch (IOException unreadable)
		{
			return "could not read " + log + ": " + unreadable.getMessage();
		}
	}
}
