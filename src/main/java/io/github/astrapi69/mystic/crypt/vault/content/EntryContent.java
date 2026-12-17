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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import lombok.Builder;

/**
 * What an entry holds and a history version holds alike: a version is "the members of an entry
 * except id, groupId, lastMoveTime and history" (docs/vault-content-9.0.md, 2.4 and decision 8), so
 * both are this record, and an entry adds its identity.
 *
 * <p>
 * The five character members are {@code char[]} (decision 18), so that they can be overwritten: the
 * record owns the arrays it is given and hands out the arrays themselves, never a copy, so a copy
 * is the caller's choice and {@link #wipe()} reaches the only one there is. Equality is by the
 * content of the characters and {@link #toString()} names no member's text.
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
public record EntryContent(char[] title, char[] userName, char[] password, char[] url, char[] notes,
	Integer iconIndex, Boolean expires, Instant expiryTime, Instant creationTime,
	Instant lastAccessTime, Instant lastModificationTime, List<CustomField> customFields,
	List<String> attachmentIds, JsonValue.JsonObject extensions,
	Map<String, JsonValue> additionalMembers) {

	/**
	 * The builder, whose generated {@code toString} would print the characters of the five members;
	 * this one prints no member.
	 */
	public static class EntryContentBuilder
	{

		/** Names no member, since the characters of five of them are secrets. */
		@Override
		public String toString()
		{
			return "EntryContent.EntryContentBuilder[members withheld]";
		}
	}

	/** Normalizes the collections. */
	public EntryContent {
		customFields = Normalized.list(customFields);
		attachmentIds = Normalized.list(attachmentIds);
		additionalMembers = Normalized.members(additionalMembers);
	}

	/** Overwrites the five character members with zeros. */
	public void wipe()
	{
		for (char[] secret : new char[][] { title, userName, password, url, notes })
		{
			if (secret != null)
			{
				Arrays.fill(secret, '\0');
			}
		}
	}

	@Override
	public boolean equals(final Object other)
	{
		return other instanceof EntryContent content && Arrays.equals(title, content.title)
			&& Arrays.equals(userName, content.userName)
			&& Arrays.equals(password, content.password) && Arrays.equals(url, content.url)
			&& Arrays.equals(notes, content.notes) && Objects.equals(iconIndex, content.iconIndex)
			&& Objects.equals(expires, content.expires)
			&& Objects.equals(expiryTime, content.expiryTime)
			&& Objects.equals(creationTime, content.creationTime)
			&& Objects.equals(lastAccessTime, content.lastAccessTime)
			&& Objects.equals(lastModificationTime, content.lastModificationTime)
			&& customFields.equals(content.customFields)
			&& attachmentIds.equals(content.attachmentIds)
			&& Objects.equals(extensions, content.extensions)
			&& additionalMembers.equals(content.additionalMembers);
	}

	@Override
	public int hashCode()
	{
		int result = Objects.hash(iconIndex, expires, expiryTime, creationTime, lastAccessTime,
			lastModificationTime, customFields, attachmentIds, extensions, additionalMembers);
		for (char[] secret : new char[][] { title, userName, password, url, notes })
		{
			result = 31 * result + Arrays.hashCode(secret);
		}
		return result;
	}

	/** Names which members are present and how long they are, never their text. */
	@Override
	public String toString()
	{
		return "EntryContent[title=" + describe(title) + ", userName=" + describe(userName)
			+ ", password=" + describe(password) + ", url=" + describe(url) + ", notes="
			+ describe(notes) + ", lastModificationTime=" + lastModificationTime + "]";
	}

	private static String describe(final char[] secret)
	{
		return secret == null ? "absent" : secret.length + " characters";
	}
}
