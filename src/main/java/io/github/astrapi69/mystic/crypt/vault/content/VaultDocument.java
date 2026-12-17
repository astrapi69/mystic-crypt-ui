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
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import lombok.Builder;

/**
 * The root of the 9.0 vault content document (docs/vault-content-9.0.md, 2.1): the logical model
 * between the JSON tree and the application's objects. Two documents are equal when their values
 * are, unknown members and extensions included.
 *
 * @param vaultId
 *            the UUID of the vault, never changes for its life
 * @param lastModificationTime
 *            changes when a root setting or the root extensions change
 * @param groups
 *            at least one, exactly one without a parent; array order is sibling order
 * @param entries
 *            may be empty; array order is order within a group
 * @param attachments
 *            the index of the blob area, may be empty
 * @param tombstones
 *            the deletions, may be empty
 * @param approvedPlugins
 *            the optional plugin allow-list, empty when absent
 * @param extensions
 *            arbitrary JSON the host never interprets, null when absent
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record VaultDocument(String vaultId, Instant lastModificationTime, List<VaultGroup> groups,
	List<VaultEntry> entries, List<AttachmentInfo> attachments, List<Tombstone> tombstones,
	List<ApprovedPlugin> approvedPlugins, JsonValue.JsonObject extensions,
	Map<String, JsonValue> additionalMembers) {

	/** Normalizes the collections. */
	public VaultDocument {
		groups = Normalized.list(groups);
		entries = Normalized.list(entries);
		attachments = Normalized.list(attachments);
		tombstones = Normalized.list(tombstones);
		approvedPlugins = Normalized.list(approvedPlugins);
		additionalMembers = Normalized.members(additionalMembers);
	}

	/** Overwrites the character members of every entry and history version. */
	public void wipe()
	{
		entries.forEach(VaultEntry::wipe);
	}
}
