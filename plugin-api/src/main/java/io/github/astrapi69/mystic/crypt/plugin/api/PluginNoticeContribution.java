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

import java.util.List;

import org.pf4j.ExtensionPoint;

/**
 * A plugin that has something to say that cannot wait until the user opens its window declares
 * this: a key that is about to expire, for example (#642).
 * <p>
 * The host asks after a database was opened and after the workspace was unlocked, and shows the
 * answer in a strip at the lower edge of its window, which takes neither the focus nor a click
 * before the user can go on. The strip goes when the workspace is locked or the database is closed.
 * A notice the user dismissed does not come back while the application runs, unless its text
 * changed.
 * <p>
 * Say only what the user asked to be told about, by a setting for example, and leave out what they
 * can do nothing about.
 */
public interface PluginNoticeContribution extends ExtensionPoint
{

	/**
	 * What the plugin has to say now. The host calls this on a thread of its own, so reading a file
	 * here does not hold the window up, and nothing here may touch a component
	 *
	 * @param hostWindow
	 *            the application's window, for the actions of the notices
	 * @return the notices, never {@code null}, empty when there is nothing to say
	 */
	List<PluginNotice> noticesFor(HostWindow hostWindow);
}
