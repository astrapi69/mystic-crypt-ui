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
package io.github.astrapi69.mystic.crypt.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.plugin.PluginNotices.Source;
import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNoticeContribution;

/** {@link PluginNotices} asks every plugin and leaves out what the user dismissed */
class PluginNoticesTest
{

	private static final PluginNotice EXPIRES = notice("The key expires on 2028-10-09");

	private static final PluginNotice FULL = notice("The medium is full");

	private final PluginNotices notices = new PluginNotices();

	/** What a plugin can do instead of answering */
	private enum Failure
	{
		THROWS(hostWindow -> {
			throw new IllegalStateException("no home");
		}),

		DOES_NOT_FIT(hostWindow -> {
			throw new NoClassDefFoundError("a class of another version");
		}),

		ANSWERS_NULL(hostWindow -> null);

		private final PluginNoticeContribution contribution;

		Failure(final PluginNoticeContribution contribution)
		{
			this.contribution = contribution;
		}
	}

	@Test
	@DisplayName("the notices of all plugins come in the order of the plugins")
	void askedOf_isEveryAnswer()
	{
		assertEquals(List.of(EXPIRES, FULL), notices.askedOf(
			List.of(says("release-key", EXPIRES), says("silent"), says("media", FULL)), null));
	}

	@Test
	@DisplayName("a plugin is handed the window its actions open in")
	void askedOf_handsTheWindowOver()
	{
		HostWindow window = new WindowOfNobody();
		AtomicReference<HostWindow> handed = new AtomicReference<>();

		notices.askedOf(List.of(new Source("release-key", hostWindow -> {
			handed.set(hostWindow);
			return List.of();
		})), window);

		assertSame(window, handed.get());
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Failure.class)
	@DisplayName("a plugin that fails says nothing, and the others are still heard")
	void aPluginThatFails_doesNotSilenceTheOthers(final Failure failure)
	{
		assertEquals(List.of(FULL), notices.askedOf(
			List.of(new Source("broken", failure.contribution), says("media", FULL)), null));
	}

	@Test
	@DisplayName("a dismissed notice stays away until its text changes")
	void dismiss_holdsForTheSameText()
	{
		notices.dismiss(EXPIRES);

		assertEquals(List.of(FULL),
			notices.askedOf(List.of(says("release-key", EXPIRES, FULL)), null));
		PluginNotice expired = notice("The key expired on 2028-10-09");
		assertEquals(List.of(expired),
			notices.askedOf(List.of(says("release-key", expired)), null));
	}

	private static PluginNotice notice(final String text)
	{
		return new PluginNotice(text, "Show", () -> {
		});
	}

	private static Source says(final String pluginId, final PluginNotice... said)
	{
		return new Source(pluginId, hostWindow -> List.of(said));
	}

	/** A window nothing opens in */
	private static final class WindowOfNobody implements HostWindow
	{

		@Override
		public void openTool(final String title, final java.awt.Component tool)
		{
			throw new UnsupportedOperationException(title);
		}

		@Override
		public void open(final javax.swing.JInternalFrame toolWindow)
		{
			throw new UnsupportedOperationException(toolWindow.getTitle());
		}

		@Override
		public java.awt.Window getDialogOwner()
		{
			return null;
		}
	}
}
