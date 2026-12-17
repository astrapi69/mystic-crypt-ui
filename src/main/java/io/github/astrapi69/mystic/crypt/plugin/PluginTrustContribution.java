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

import java.nio.file.Path;

/**
 * A source of trusted plugin keys that only a development build has (#1093): the host asks every
 * provider the class path offers through {@link java.util.ServiceLoader}, and a jar of a release
 * version holds no provider, because the development source set is not packed into it. The boundary
 * is therefore the artifact and not a property, a path or a file in a profile, all of which an
 * installed application's launchers and environment can set.
 */
@FunctionalInterface
public interface PluginTrustContribution
{

	/**
	 * The keys this source adds to the trust set
	 *
	 * @param pluginsDirectory
	 *            the plugins directory the host is about to load from
	 * @return the keys to add, an empty set for none
	 */
	PluginTrustSet trustFor(Path pluginsDirectory);
}
