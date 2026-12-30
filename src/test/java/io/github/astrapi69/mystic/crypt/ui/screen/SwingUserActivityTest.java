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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.awt.AWTEvent;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.AWTEventListenerProxy;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * What counts as something the user did, and that the check comes on the event thread (#1436).
 */
class SwingUserActivityTest
{

	private static final Duration LONGER_THAN_A_TEST = Duration.ofHours(1);

	private static final JPanel PANEL = new JPanel();

	/** Another part of the application listens as well, and goes on listening */
	private final AWTEventListener anotherListener = event -> {
	};

	private final AtomicInteger done = new AtomicInteger();

	private final SwingUserActivity activity = new SwingUserActivity();

	@BeforeEach
	void anotherPartListens()
	{
		Toolkit.getDefaultToolkit().addAWTEventListener(anotherListener, AWTEvent.KEY_EVENT_MASK);
	}

	@AfterEach
	void stopWatching()
	{
		activity.stop();
		Toolkit.getDefaultToolkit().removeAWTEventListener(anotherListener);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatTheUserDoes")
	@DisplayName("what the user does with the keyboard or the mouse counts")
	void whatTheUserDoesCounts(final String name, final AWTEvent event) throws Exception
	{
		activity.watch(done::incrementAndGet, LONGER_THAN_A_TEST, this::noCheck);

		dispatch(event);

		assertEquals(1, done.get());
	}

	static Stream<Arguments> whatTheUserDoes()
	{
		return Stream.of(
			arguments("a key is pressed",
				new KeyEvent(PANEL, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_A, 'a')),
			arguments("a mouse button is pressed",
				new MouseEvent(PANEL, MouseEvent.MOUSE_PRESSED, 0L, 0, 1, 1, 1, false)),
			arguments("the mouse is moved",
				new MouseEvent(PANEL, MouseEvent.MOUSE_MOVED, 0L, 0, 1, 1, 0, false)),
			arguments("the mouse is dragged",
				new MouseEvent(PANEL, MouseEvent.MOUSE_DRAGGED, 0L, 0, 1, 1, 0, false)),
			arguments("the wheel is turned", new MouseWheelEvent(PANEL, MouseEvent.MOUSE_WHEEL, 0L,
				0, 1, 1, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatHappensByItself")
	@DisplayName("what happens without the user does not count")
	void whatHappensByItselfDoesNotCount(final String name, final AWTEvent event) throws Exception
	{
		activity.watch(done::incrementAndGet, LONGER_THAN_A_TEST, this::noCheck);

		dispatch(event);

		assertEquals(0, done.get());
	}

	static Stream<Arguments> whatHappensByItself()
	{
		return Stream.of(
			arguments("a panel gets the focus", new FocusEvent(PANEL, FocusEvent.FOCUS_GAINED)),
			arguments("a panel is resized",
				new ComponentEvent(PANEL, ComponentEvent.COMPONENT_RESIZED)));
	}

	@Test
	@DisplayName("it is checked again and again, on the event thread, and that is no activity")
	void theCheckComesRepeatedlyOnTheEventThread() throws Exception
	{
		CountDownLatch checks = new CountDownLatch(3);
		AtomicBoolean elsewhere = new AtomicBoolean();

		activity.watch(done::incrementAndGet, Duration.ofMillis(5), () -> {
			elsewhere.compareAndSet(false, !SwingUtilities.isEventDispatchThread());
			checks.countDown();
		});

		assertTrue(checks.await(30, TimeUnit.SECONDS), "it was not checked three times");
		assertEquals(false, elsewhere.get(), "a check may lock and show a dialog");
		assertEquals(0, done.get());
	}

	@Test
	@DisplayName("after the stop nothing is told and nothing stays behind at the toolkit")
	void nothingStaysBehind_afterTheStop() throws Exception
	{
		List<AWTEventListener> listenersBefore = listenersOfTheToolkit();
		AtomicInteger checks = new AtomicInteger();
		activity.watch(done::incrementAndGet, Duration.ofMillis(5), checks::incrementAndGet);

		SwingUtilities.invokeAndWait(activity::stop);
		int checksAtTheStop = checks.get();
		dispatch(new KeyEvent(PANEL, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_A, 'a'));
		TimeUnit.MILLISECONDS.sleep(100);
		SwingUtilities.invokeAndWait(() -> {
		});

		assertEquals(0, done.get());
		assertEquals(checksAtTheStop, checks.get());
		assertEquals(listenersBefore, listenersOfTheToolkit());
	}

	@Test
	@DisplayName("watching again replaces the watch before it")
	void watchingAgainReplacesTheWatchBeforeIt() throws Exception
	{
		AtomicInteger before = new AtomicInteger();
		activity.watch(before::incrementAndGet, LONGER_THAN_A_TEST, this::noCheck);

		activity.watch(done::incrementAndGet, LONGER_THAN_A_TEST, this::noCheck);
		dispatch(new KeyEvent(PANEL, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_A, 'a'));

		assertEquals(0, before.get());
		assertEquals(1, done.get());
	}

	/** The toolkit wraps each listener anew at every call, so the wrappers are taken off */
	private static List<AWTEventListener> listenersOfTheToolkit()
	{
		return Stream.of(Toolkit.getDefaultToolkit().getAWTEventListeners())
			.map(listener -> listener instanceof AWTEventListenerProxy proxy
				? proxy.getListener()
				: listener)
			.toList();
	}

	private void noCheck()
	{
		throw new AssertionError("the interval is longer than the test");
	}

	private static void dispatch(final AWTEvent event) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager()
			.redispatchEvent(PANEL, event));
	}
}
