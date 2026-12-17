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
package io.github.astrapi69.mystic.crypt.vault.content;

import java.util.HashMap;
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.json.ParseObserver;

/**
 * Holds the string limit and the element counts of docs/vault-content-9.0.md 2.7 while the JSON
 * tree is built: a key or a string above {@code maxStringLength} and an array that grows beyond its
 * count limit are refused at the element that crosses the line, not after the whole document is in
 * memory.
 */
final class ContentParseLimits implements ParseObserver
{

	private static final String ENTRIES = "$.entries[]";

	private final int maxStringLength;

	private final Map<String, Count> counts = new HashMap<>();

	ContentParseLimits(final VaultContentLimits limits)
	{
		this.maxStringLength = limits.maxStringLength();
		counts.put("$.groups", new Count(limits.maxGroups(), "maxGroups"));
		counts.put("$.entries", new Count(limits.maxEntries(), "maxEntries"));
		counts.put("$.tombstones", new Count(limits.maxTombstones(), "maxTombstones"));
		counts.put("$.approvedPlugins",
			new Count(limits.maxApprovedPlugins(), "maxApprovedPlugins"));
		counts.put(ENTRIES + ".history",
			new Count(limits.maxHistoryVersions(), "maxHistoryVersions"));
		for (String owner : new String[] { ENTRIES, ENTRIES + ".history[]" })
		{
			counts.put(owner + ".customFields",
				new Count(limits.maxCustomFields(), "maxCustomFields"));
			counts.put(owner + ".attachmentIds",
				new Count(limits.maxAttachmentIds(), "maxAttachmentIds"));
		}
	}

	@Override
	public void key(final String path, final String key)
	{
		VaultContentLimits.checkCount(key.length(), maxStringLength, "maxStringLength",
			path + "." + key);
	}

	@Override
	public void string(final String path, final String value)
	{
		VaultContentLimits.checkCount(value.length(), maxStringLength, "maxStringLength", path);
	}

	@Override
	public void secretString(final String path, final int length)
	{
		VaultContentLimits.checkCount(length, maxStringLength, "maxStringLength", path);
	}

	@Override
	public void arrayElement(final String shape, final String path, final int index)
	{
		Count count = counts.get(shape);
		if (count != null)
		{
			VaultContentLimits.checkCount(index + 1L, count.limit(), count.name(),
				path.substring(0, path.lastIndexOf('[')));
		}
	}

	private record Count(long limit, String name) {
	}
}
