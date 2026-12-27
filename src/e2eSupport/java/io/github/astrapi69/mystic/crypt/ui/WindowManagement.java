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

import java.awt.Rectangle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Pause;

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
 * <p>
 * On 2026-12-26 a repair did not help (run 51870570236): the step clicked although no visible X
 * window of the dialog was left, and the failure did not say why it had repaired. So the state is
 * read again after a repair ({@link #requireManaged}), and every reason is kept
 * ({@link #repairReasons}).
 */
final class WindowManagement
{

	private static final List<String> REPAIR_REASONS = new CopyOnWriteArrayList<>();

	private static final Pattern ROOT = Pattern.compile("Root window id: (0x[0-9a-fA-F]+)");

	private static final Pattern PARENT = Pattern.compile("Parent window id: (0x[0-9a-fA-F]+)");

	private static final Pattern ACTIVE = Pattern.compile("# (0x[0-9a-fA-F]+)");

	private static final int FLUXBOX_LOG_LINES = 30;

	private static final long MANAGED_TIMEOUT_MILLIS = 5000;

	private static final int MANAGED_READ_INTERVAL_MILLIS = 100;

	private static final String TIME_PROPERTY = "_MYSTIC_CRYPT_UI_TEST_TIME";

	private static final List<String> SET_THE_TIME_PROPERTY = List.of("xprop", "-root", "-format",
		TIME_PROPERTY, "32c", "-set", TIME_PROPERTY, "1");

	private WindowManagement()
	{
	}

	/**
	 * Lets the window manager know the current time of the display, for a test in which the next
	 * window has to have the keyboard.
	 * <p>
	 * fluxbox 1.3.7 asks a new window to take the focus with the time of the last event that
	 * carried one, and a click inside a window is not such an event. When the main window got the
	 * focus after that time, the X server ignores the request, and the dialog stands there without
	 * the keyboard. Measured on 2026-12-26 with the "New node" dialog after a sign-in: 10 of 12
	 * times without this, 0 of 12 with a current time. The change of a property of the root window
	 * carries the time, and the window manager reads it before it hears of the next window
	 */
	static void passTheTime()
	{
		String answer = XServerScene.output(SET_THE_TIME_PROPERTY);
		if (!answer.isEmpty())
		{
			throw new IllegalStateException(
				String.join(" ", SET_THE_TIME_PROPERTY) + " answered: " + answer);
		}
	}

	/**
	 * The number of repairs made in this JVM
	 *
	 * @return how often {@link #repair} hid and showed a dialog again
	 */
	static int repairs()
	{
		return REPAIR_REASONS.size();
	}

	/**
	 * Why each repair of this JVM was made, in their order
	 *
	 * @return what {@link #unmanagedReason} had found before each {@link #repair}, empty when there
	 *         was none
	 */
	static List<String> repairReasons()
	{
		return List.copyOf(REPAIR_REASONS);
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
		if (ids.stream().noneMatch(WindowManagement::isFramed))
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
	 * Tells whether the window manager has put a window into a frame
	 *
	 * @param id
	 *            the id of the window, as xwininfo takes it
	 * @return false when the window stands directly under the root, or is gone
	 */
	static boolean isFramed(final String id)
	{
		String tree = XServerScene.output(List.of("xwininfo", "-id", id, "-tree"));
		Matcher root = ROOT.matcher(tree);
		Matcher parent = PARENT.matcher(tree);
		return root.find() && parent.find() && !root.group(1).equals(parent.group(1));
	}

	/**
	 * A dialog the window manager manages
	 *
	 * @param placed
	 *            where the dialog stands on the screen
	 * @param active
	 *            whether it is the active window of the application
	 * @param repairedBecause
	 *            what {@link #unmanagedReason} had found before the repair, null without a repair
	 */
	record Managed(Rectangle placed, boolean active, String repairedBecause) {
	}

	/**
	 * Waits until the dialog stands still, makes it the active window, and repairs it once when the
	 * window manager does not manage it
	 *
	 * @param title
	 *            the dialog's title, as its X window is named
	 * @param dialog
	 *            the dialog, showing
	 * @return the dialog's state afterwards
	 * @throws AssertionError
	 *             if the window manager does not manage the dialog after the repair either
	 */
	static Managed bringUnderTheWindowManager(final String title, final java.awt.Dialog dialog)
	{
		Rectangle placed = UiTestSpeed.awaitSettled(dialog)[0];
		boolean active = UiTestSpeed.activate(dialog);
		String unmanaged = unmanagedReason(title);
		if (unmanaged != null)
		{
			repair(dialog, unmanaged);
			placed = UiTestSpeed.awaitSettled(dialog)[0];
			active = UiTestSpeed.activate(dialog);
			requireManaged(title, unmanaged);
		}
		return new Managed(placed, active, unmanaged);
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
		REPAIR_REASONS.add(reason);
		System.out.println("[962 repair " + REPAIR_REASONS.size() + "] " + reason
			+ "; the dialog is hidden and shown again");
		GuiActionRunner.execute(() -> dialog.setVisible(false));
		SwingUtilities.invokeLater(() -> dialog.setVisible(true));
	}

	/**
	 * Waits until the window manager manages a dialog that was repaired, at most
	 * {@value #MANAGED_TIMEOUT_MILLIS} ms. A dialog it still does not manage fails here, with the
	 * reason of the repair and what is wrong now, before a click goes to whatever lies there
	 * instead.
	 *
	 * @param title
	 *            the dialog's title, as its X window is named
	 * @param repairedBecause
	 *            what {@link #unmanagedReason} had found before the repair
	 * @throws AssertionError
	 *             if the window manager does not manage the dialog in time
	 */
	static void requireManaged(final String title, final String repairedBecause)
	{
		long deadline = System.currentTimeMillis() + MANAGED_TIMEOUT_MILLIS;
		String reason = unmanagedReason(title);
		while (reason != null && System.currentTimeMillis() < deadline)
		{
			Pause.pause(MANAGED_READ_INTERVAL_MILLIS);
			reason = unmanagedReason(title);
		}
		if (reason != null)
		{
			throw new AssertionError(
				"the window manager does not manage the dialog '" + title + "' after the repair: "
					+ reason + ". It was repaired because of: " + repairedBecause + " (#962)\n"
					+ diagnostics(title) + "\nThe X server:\n" + XServerScene.read());
		}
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
