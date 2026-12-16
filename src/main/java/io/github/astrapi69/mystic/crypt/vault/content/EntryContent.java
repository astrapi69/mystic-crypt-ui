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
 * What an entry holds and a history version holds alike: a version is "the members of an entry
 * except id, groupId, lastMoveTime and history" (docs/vault-content-9.0.md, 2.4 and decision 8), so
 * both are this record, and an entry adds its identity.
 *
 * <p>
 * TODO(clarify): decision 18 asks for the six character members to be held as {@code char[]} so
 * that they can be overwritten. This slice has no tokenizer of its own yet (it belongs to the
 * container slice), the JSON layer reads Strings, so the model holds Strings; the mapper hands the
 * application {@code char[]}s. Assumption: the wipeable path is built together with the container.
 *
 * @param title
 *            any text, null when absent
 * @param userName
 *            any text, null when absent
 * @param password
 *            any text, null when absent
 * @param url
 *            any text, null when absent
 * @param notes
 *            any text, null when absent
 * @param iconIndex
 *            0 to 68, null when absent
 * @param expires
 *            null when absent, which reads as false
 * @param expiryTime
 *            present only with {@code expires} true
 * @param creationTime
 *            null when absent
 * @param lastAccessTime
 *            null when absent
 * @param lastModificationTime
 *            required
 * @param customFields
 *            in the user's order, duplicates kept
 * @param attachmentIds
 *            the ids of the attachments this entry or version names
 * @param extensions
 *            arbitrary JSON the host never interprets, null when absent
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record EntryContent(String title, String userName, String password, String url, String notes,
	Integer iconIndex, Boolean expires, Instant expiryTime, Instant creationTime,
	Instant lastAccessTime, Instant lastModificationTime, List<CustomField> customFields,
	List<String> attachmentIds, JsonValue.JsonObject extensions,
	Map<String, JsonValue> additionalMembers) {

	/** Normalizes the collections. */
	public EntryContent {
		customFields = Normalized.list(customFields);
		attachmentIds = Normalized.list(attachmentIds);
		additionalMembers = Normalized.members(additionalMembers);
	}
}
