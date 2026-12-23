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
 * The record of a deleted entry or group (docs/vault-content-9.0.md, 2.4).
 *
 * @param objectType
 *            {@link #ENTRY} or {@link #GROUP}; another value is kept only when the container's
 *            minor version is newer than the reader's
 * @param objectId
 *            the UUID of the deleted object
 * @param deletionTime
 *            when it was deleted
 * @param extensions
 *            arbitrary JSON the host never interprets, null when absent
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record Tombstone(String objectType, String objectId, Instant deletionTime,
	JsonValue.JsonObject extensions, Map<String, JsonValue> additionalMembers) {

	/** The object type of a deleted entry. */
	public static final String ENTRY = "entry";

	/** The object type of a deleted group. */
	public static final String GROUP = "group";

	/** Normalizes the members. */
	public Tombstone {
		additionalMembers = Normalized.members(additionalMembers);
	}
}
