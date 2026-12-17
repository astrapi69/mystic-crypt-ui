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

import java.time.Instant;
import java.util.List;

import lombok.Builder;

/**
 * An entry of the 9.0 vault content (docs/vault-content-9.0.md, 2.3): flat, naming its group.
 *
 * @param id
 *            the UUID of the entry
 * @param groupId
 *            the id of the group the entry is in
 * @param lastMoveTime
 *            equals the creation or migration time until the entry is moved
 * @param content
 *            what the entry holds now
 * @param history
 *            the earlier versions, oldest first; a version has no identity of its own
 */
@Builder(toBuilder = true)
public record VaultEntry(String id, String groupId, Instant lastMoveTime, EntryContent content,
	List<EntryContent> history) {

	/** Normalizes the history. */
	public VaultEntry {
		history = Normalized.list(history);
	}

	/** Overwrites the character members of the entry and of every history version. */
	public void wipe()
	{
		if (content != null)
		{
			content.wipe();
		}
		history.forEach(EntryContent::wipe);
	}
}
