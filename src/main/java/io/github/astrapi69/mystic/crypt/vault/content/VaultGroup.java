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
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import lombok.Builder;

/**
 * A group of the 9.0 vault content (docs/vault-content-9.0.md, 2.2). The order among siblings is
 * the order of the groups in {@link VaultDocument#groups()}.
 *
 * @param id
 *            the UUID of the group
 * @param parentId
 *            the id of the parent group, null only on the one root group
 * @param name
 *            any text, may be empty
 * @param leaf
 *            the user's "Is leaf" choice: a leaf group is the parent of no group
 * @param iconIndex
 *            0 to 68, null when absent
 * @param lastModificationTime
 *            required
 * @param lastMoveTime
 *            required
 * @param creationTime
 *            KDBX import only today, null when absent
 * @param lastAccessTime
 *            KDBX import only today, null when absent
 * @param expires
 *            KDBX import only today, null when absent
 * @param expiryTime
 *            null when absent; a group is exempt from the entry rule that ties it to
 *            {@code expires}
 * @param recycleBin
 *            KDBX import only today, null when absent
 * @param keepassUuid
 *            the UUID of the KeePass group, kept for the export, not an identity, null when absent
 * @param extensions
 *            arbitrary JSON the host never interprets, null when absent
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record VaultGroup(String id, String parentId, String name, boolean leaf, Integer iconIndex,
	Instant lastModificationTime, Instant lastMoveTime, Instant creationTime,
	Instant lastAccessTime, Boolean expires, Instant expiryTime, Boolean recycleBin,
	String keepassUuid, JsonValue.JsonObject extensions, Map<String, JsonValue> additionalMembers) {

	/** Normalizes the members. */
	public VaultGroup {
		additionalMembers = Normalized.members(additionalMembers);
	}
}
