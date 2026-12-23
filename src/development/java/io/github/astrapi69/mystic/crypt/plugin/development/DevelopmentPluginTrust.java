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
package io.github.astrapi69.mystic.crypt.plugin.development;

import java.nio.file.Path;

import io.github.astrapi69.mystic.crypt.plugin.PluginTrustContribution;
import io.github.astrapi69.mystic.crypt.plugin.PluginTrustSet;

/**
 * The keys a development build trusts beside the embedded ones: those of the
 * {@value DevelopmentTrustFile#FILE_NAME} in the configuration directory, the parent of the plugins
 * directory. {@code make run} writes it for the isolated profile and the end-to-end suites for the
 * temporary home of a test; both with a key made for that run.
 * <p>
 * This class is in the {@code development} source set, which the jar of a release version does not
 * contain (#1093). In such a jar nothing reads the file, whatever it holds.
 */
public final class DevelopmentPluginTrust implements PluginTrustContribution
{

	@Override
	public PluginTrustSet trustFor(final Path pluginsDirectory)
	{
		Path configurationDirectory = pluginsDirectory.toAbsolutePath().getParent();
		if (configurationDirectory == null)
		{
			return PluginTrustSet.EMPTY;
		}
		return new PluginTrustSet(DevelopmentTrustFile.read(configurationDirectory));
	}
}
