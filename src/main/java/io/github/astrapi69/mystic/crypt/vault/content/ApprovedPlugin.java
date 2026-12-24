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
 * One element of the optional plugin allow-list (docs/vault-content-9.0.md, 2.4, decision 16). How
 * far the list is trusted is decision 22 and not this class's business.
 *
 * @param pluginId
 *            the plugin's id, non-empty
 * @param version
 *            the plugin's version, non-empty
 * @param zipSha256
 *            64 lowercase hexadecimal characters
 * @param additionalMembers
 *            the members this version of the format does not know, kept and written back
 */
@Builder(toBuilder = true)
public record ApprovedPlugin(String pluginId, String version, String zipSha256,
	Map<String, JsonValue> additionalMembers) {

	/** Normalizes the members. */
	public ApprovedPlugin {
		additionalMembers = Normalized.members(additionalMembers);
	}
}
