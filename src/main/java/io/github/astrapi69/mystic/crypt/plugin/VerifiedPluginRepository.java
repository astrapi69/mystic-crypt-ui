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
import java.util.List;
import java.util.function.Supplier;

import org.pf4j.DefaultPluginRepository;

/**
 * The plugin repository of the verified plugin manager (#1093): it lists the directories the check
 * at the start found loadable and nothing else. pf4j's own repository unpacks every zip it finds,
 * whoever signed it, loads every directory as it is and every jar, which is exactly what the check
 * exists to stop; this one unpacks nothing, so a zip nobody vouched for stays a file.
 */
final class VerifiedPluginRepository extends DefaultPluginRepository
{

	private final Supplier<PluginStartReport> report;

	VerifiedPluginRepository(final List<Path> pluginsRoots,
		final Supplier<PluginStartReport> report)
	{
		super(pluginsRoots);
		this.report = report;
	}

	@Override
	public List<Path> getPluginPaths()
	{
		return report.get().loadableDirectories();
	}
}
