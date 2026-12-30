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
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Maps one group of today's tree to a {@link VaultGroup} (docs/vault-content-9.0.md, 4.2 and 4.3):
 * the node's {@code leaf} wins and is cleared for a group with children, the nine property keys of
 * 4.3 become members, any other key is refused (its value is a typed Java object with no JSON form
 * in the schema), and a required time that has no value gets the migration time (2.6).
 */
final class GroupMapper
{

	private static final Set<String> KNOWN_KEYS = Set.of(GenericTreeElement.DEFAULT_CONTENT_KEY,
		VaultSidecar.GROUP_ID_PROPERTY, KeePassTreeConverter.KEEPASS_UUID_PROPERTY,
		KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY,
		KeePassTreeConverter.KEEPASS_RECYCLE_BIN_PROPERTY,
		KeePassTreeConverter.KEEPASS_CREATION_TIME_PROPERTY,
		KeePassTreeConverter.KEEPASS_LAST_MODIFICATION_TIME_PROPERTY,
		KeePassTreeConverter.KEEPASS_LAST_ACCESS_TIME_PROPERTY,
		KeePassTreeConverter.KEEPASS_EXPIRY_TIME_PROPERTY,
		KeePassTreeConverter.KEEPASS_EXPIRES_PROPERTY);

	private final Instant migrationTime;

	private final ReportCollector report;

	GroupMapper(final Instant migrationTime, final ReportCollector report)
	{
		this.migrationTime = migrationTime;
		this.report = report;
	}

	VaultGroup map(final LegacyTree.Group group, final String id, final String parentId,
		final String where)
	{
		Map<String, Object> properties = group.element().getProperties() == null
			? Map.of()
			: group.element().getProperties();
		checkKeys(properties, where);
		boolean leaf = group.leaf();
		if (leaf && group.hasChildren())
		{
			leaf = false;
			report.leafFlagCleared();
		}
		Instant creationTime = timeOf(properties,
			KeePassTreeConverter.KEEPASS_CREATION_TIME_PROPERTY, where);
		Instant modification = timeOf(properties,
			KeePassTreeConverter.KEEPASS_LAST_MODIFICATION_TIME_PROPERTY, where);
		return VaultGroup.builder().id(id).parentId(parentId)
			.name(group.element().getName() == null ? "" : group.element().getName()).leaf(leaf)
			.iconIndex(iconIndexOf(properties, where))
			.lastModificationTime(modification != null ? modification : migrationTime)
			.lastMoveTime(creationTime != null ? creationTime : migrationTime)
			.creationTime(creationTime)
			.lastAccessTime(
				timeOf(properties, KeePassTreeConverter.KEEPASS_LAST_ACCESS_TIME_PROPERTY, where))
			.expires(flagOf(properties, KeePassTreeConverter.KEEPASS_EXPIRES_PROPERTY, where))
			.expiryTime(
				timeOf(properties, KeePassTreeConverter.KEEPASS_EXPIRY_TIME_PROPERTY, where))
			.recycleBin(
				flagOf(properties, KeePassTreeConverter.KEEPASS_RECYCLE_BIN_PROPERTY, where))
			.keepassUuid(uuidOf(properties, where)).build();
	}

	private static void checkKeys(final Map<String, Object> properties, final String where)
	{
		for (String key : properties.keySet())
		{
			if (!KNOWN_KEYS.contains(key))
			{
				throw new VaultMappingException(where + " carries the property \"" + key
					+ "\", which no code of this application writes and the 9.0 document cannot "
					+ "carry; the migration is refused");
			}
		}
	}

	private Instant timeOf(final Map<String, Object> properties, final String key,
		final String where)
	{
		Object value = properties.get(key);
		if (value == null)
		{
			return null;
		}
		if (!(value instanceof String text))
		{
			throw new VaultMappingException(where + " holds the property " + key + " as "
				+ value.getClass().getSimpleName() + ", not as text; the migration is refused");
		}
		try
		{
			return MappingTimes.checked(Instant.parse(text), where + " " + key);
		}
		catch (DateTimeParseException e)
		{
			throw new VaultMappingException(
				where + " holds the property " + key + " as text that is no time", e);
		}
	}

	private static Boolean flagOf(final Map<String, Object> properties, final String key,
		final String where)
	{
		Object value = properties.get(key);
		if (value == null)
		{
			return null;
		}
		if (value instanceof Boolean flag)
		{
			return flag;
		}
		throw new VaultMappingException(where + " holds the property " + key + " as "
			+ value.getClass().getSimpleName() + ", not as a boolean; the migration is refused");
	}

	private Integer iconIndexOf(final Map<String, Object> properties, final String where)
	{
		Object value = properties.get(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY);
		if (value == null)
		{
			return null;
		}
		if (!(value instanceof Integer index))
		{
			throw new VaultMappingException(
				where + " holds the property " + KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY
					+ " as " + value.getClass().getSimpleName()
					+ ", not as an integer; the migration is refused");
		}
		if (index < 0 || index > KeePassIcons.HIGHEST_INDEX)
		{
			report.iconDropped();
			return null;
		}
		return index;
	}

	private static String uuidOf(final Map<String, Object> properties, final String where)
	{
		Object value = properties.get(KeePassTreeConverter.KEEPASS_UUID_PROPERTY);
		if (value == null)
		{
			return null;
		}
		if (value instanceof UUID uuid)
		{
			return uuid.toString();
		}
		if (value instanceof String text)
		{
			try
			{
				return UUID.fromString(text).toString();
			}
			catch (IllegalArgumentException e)
			{
				throw new VaultMappingException(where + " holds the property "
					+ KeePassTreeConverter.KEEPASS_UUID_PROPERTY + " as text that is no UUID", e);
			}
		}
		throw new VaultMappingException(
			where + " holds the property " + KeePassTreeConverter.KEEPASS_UUID_PROPERTY + " as "
				+ value.getClass().getSimpleName() + ", not as a UUID; the migration is refused");
	}
}
