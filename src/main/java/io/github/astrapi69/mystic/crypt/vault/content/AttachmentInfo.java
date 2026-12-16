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

import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import lombok.Builder;

/**
 * The metadata of an attachment, one element of the root {@code attachments} index
 * (docs/vault-content-9.0.md, 2.4). The bytes live in the container's blob area.
 *
 * @param id
 *            the UUID of the attachment
 * @param name
 *            the file name as shown; a name, not a path
 * @param length
 *            the length of the blob in bytes
 * @param offset
 *            the offset of the blob's length prefix in the blob area
 * @param sha256
 *            64 lowercase hexadecimal characters
 * @param contentType
 *            a media type, null when absent
 * @param extensions
 *            arbitrary JSON the host never interprets, null when absent
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record AttachmentInfo(String id, String name, long length, long offset, String sha256,
	String contentType, JsonValue.JsonObject extensions, Map<String, JsonValue> additionalMembers) {

	/** Normalizes the members. */
	public AttachmentInfo {
		additionalMembers = Normalized.members(additionalMembers);
	}
}
