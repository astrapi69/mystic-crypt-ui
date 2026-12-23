/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.keepass;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.linguafranca.pwdb.Entry;
import org.linguafranca.pwdb.PropertyValue;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxHistory;
import org.linguafranca.pwdb.kdbx.jackson.model.Times;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.panel.dbtree.EntryText;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * Converts entries between KeePassJava2's {@link KdbxEntry} and this application's
 * {@link MysticCryptEntryModelBean}, so that a KeePass entry taken in and given back out is the
 * entry it was: identifier, all four timestamps with the expiry flag, icon index, custom properties
 * with the protection the user gave them, attachments, and the version history (#384).
 * <p>
 * Jackson rather than Simple because Simple offers no way to read the history or to give an entry
 * back its identifier and timestamps. Where Jackson has no public setter either, the values go
 * through {@link KeePassLibraryFields}, the one class that reaches the library's fields by
 * reflection.
 * <p>
 * Three things about Jackson's entry that the order below depends on: {@code setProperty} always
 * stores a value unprotected, even the password; every property and binary setter stamps the
 * modification time; and a new entry already carries the five standard properties, empty.
 */
public final class KeePassEntryConverter
{

	private KeePassEntryConverter()
	{
	}

	/**
	 * Converts the given KeePass entry into a {@link MysticCryptEntryModelBean}, its history
	 * included
	 *
	 * @param entry
	 *            the KeePass entry to convert
	 * @return the converted entry model bean
	 */
	public static MysticCryptEntryModelBean toEntryModelBean(final KdbxEntry entry)
	{
		OffsetDateTime preciseExpiryTime = entry.getExpires()
			? toOffsetDateTime(entry.getExpiryTime())
			: null;
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder().id(entry.getUuid())
			.title(EntryText.asCharacters(entry.getProperty(Entry.STANDARD_PROPERTY_NAME_TITLE)))
			.userName(unlessUnset(entry.getProperty(Entry.STANDARD_PROPERTY_NAME_USER_NAME)))
			.password(
				EntryText.asCharacters(entry.getProperty(Entry.STANDARD_PROPERTY_NAME_PASSWORD)))
			.url(unlessUnset(entry.getProperty(Entry.STANDARD_PROPERTY_NAME_URL)))
			.notes(unlessUnset(entry.getProperty(Entry.STANDARD_PROPERTY_NAME_NOTES)))
			.expirable(entry.getExpires())
			.expires(preciseExpiryTime != null ? preciseExpiryTime.toLocalDate() : null)
			.preciseExpiryTime(preciseExpiryTime)
			.creationTime(toOffsetDateTime(entry.getCreationTime()))
			.lastAccessTime(toOffsetDateTime(entry.getLastAccessTime()))
			.lastModificationTime(toOffsetDateTime(entry.getLastModificationTime()))
			.keePassIconIndex(entry.getIcon() != null ? entry.getIcon().getIndex() : null).build();

		Set<String> protectedKeys = new LinkedHashSet<>();
		for (String propertyName : entry.getPropertyNames())
		{
			if (Entry.STANDARD_PROPERTY_NAMES.contains(propertyName))
			{
				continue;
			}
			bean.setProperty(propertyName, entry.getProperty(propertyName));
			PropertyValue value = entry.getPropertyValue(propertyName);
			if (value != null && value.isProtected())
			{
				protectedKeys.add(propertyName);
			}
		}
		bean.setProtectedPropertyKeys(protectedKeys);

		List<FileContentInfo> resources = new ArrayList<>();
		for (String binaryPropertyName : entry.getBinaryPropertyNames())
		{
			resources.add(FileContentInfo.builder().name(binaryPropertyName)
				.content(entry.getBinaryProperty(binaryPropertyName)).build());
		}
		bean.setResources(resources);

		bean.setHistory(historyOf(entry));
		return bean;
	}

	/**
	 * Converts the given {@link MysticCryptEntryModelBean} into a new KeePass entry of the given
	 * database, carrying its identifier, timestamps, protection and history
	 *
	 * @param database
	 *            the database the new entry belongs to
	 * @param bean
	 *            the entry model bean to convert
	 * @return the new KeePass entry, not yet added to any group
	 */
	public static KdbxEntry toJacksonEntry(final KdbxDatabase database,
		final MysticCryptEntryModelBean bean)
	{
		requireFieldNamesThatOverwriteNothing(bean);
		KdbxEntry entry = database.newEntry();
		// the KeePass library takes Strings for every property, so this boundary is where an
		// entry's text becomes one; the entry's own fields stay characters (#294)
		setStandardProperty(database, entry, Entry.STANDARD_PROPERTY_NAME_TITLE, bean.getTitle());
		setStandardProperty(database, entry, Entry.STANDARD_PROPERTY_NAME_USER_NAME,
			bean.getUserName());
		setStandardProperty(database, entry, Entry.STANDARD_PROPERTY_NAME_PASSWORD,
			bean.getPassword());
		setStandardProperty(database, entry, Entry.STANDARD_PROPERTY_NAME_URL, bean.getUrl());
		setStandardProperty(database, entry, Entry.STANDARD_PROPERTY_NAME_NOTES, bean.getNotes());

		Set<String> protectedKeys = bean.getProtectedPropertyKeys();
		for (String propertyName : bean.getPropertyNames())
		{
			String value = bean.getProperty(propertyName);
			boolean isProtected = protectedKeys != null && protectedKeys.contains(propertyName);
			entry.setPropertyValue(propertyName, valueOf(database, value, isProtected));
		}

		if (bean.getResources() != null)
		{
			for (FileContentInfo resource : bean.getResources())
			{
				entry.setBinaryProperty(resource.getName(), resource.getContent());
			}
		}

		if (bean.getKeePassIconIndex() != null)
		{
			entry.setIcon(database.newIcon(bean.getKeePassIconIndex()));
		}
		if (bean.getHistory() != null)
		{
			KdbxHistory history = new KdbxHistory();
			List<KdbxEntry> versions = new ArrayList<>();
			for (MysticCryptEntryModelBean version : bean.getHistory())
			{
				versions.add(toJacksonEntry(database, version));
			}
			history.setEntry(versions);
			KeePassLibraryFields.setHistory(entry, history);
		}
		if (bean.getId() != null)
		{
			KeePassLibraryFields.setUuid(entry, bean.getId());
		}
		// last: every setter above stamped the modification time with now
		KeePassLibraryFields.setTimes(entry, timesOf(bean, KeePassLibraryFields.getTimes(entry)));
		return entry;
	}

	/**
	 * Refuses an entry whose custom properties or attachments would overwrite another field in the
	 * file: the library keeps one value per name, and a property named like a standard one replaced
	 * it, so a vault that holds such a name is not exported before it loses a value silently
	 * (astrapi69/mystic-crypt-ui#865)
	 *
	 * @throws EntryFieldNameCollisionException
	 *             when a property has an empty or a standard name or a name another property has,
	 *             or two attachments have one name
	 */
	private static void requireFieldNamesThatOverwriteNothing(final MysticCryptEntryModelBean bean)
	{
		Set<String> propertyNames = new LinkedHashSet<>();
		if (bean.getProperties() != null)
		{
			for (KeyValuePair<String, String> property : bean.getProperties())
			{
				String name = property.getKey();
				EntryFieldNames.problemOf(name, propertyNames).ifPresent(problem -> {
					throw collisionOf(bean, name, EntryFieldNameCollisionException.Kind.PROPERTY,
						problem);
				});
				propertyNames.add(name);
			}
		}
		Set<String> attachmentNames = new LinkedHashSet<>();
		if (bean.getResources() != null)
		{
			for (FileContentInfo resource : bean.getResources())
			{
				if (!attachmentNames.add(resource.getName()))
				{
					throw collisionOf(bean, resource.getName(),
						EntryFieldNameCollisionException.Kind.ATTACHMENT,
						EntryFieldNames.Problem.DUPLICATE);
				}
			}
		}
	}

	private static EntryFieldNameCollisionException collisionOf(
		final MysticCryptEntryModelBean bean, final String fieldName,
		final EntryFieldNameCollisionException.Kind kind, final EntryFieldNames.Problem problem)
	{
		String title = bean.getTitle() == null ? "" : new String(bean.getTitle());
		return new EntryFieldNameCollisionException(title, bean.getPath(), fieldName, kind,
			problem);
	}

	/**
	 * User name, URL or notes as the vault has always carried them: null when the file does not set
	 * the field. Jackson reads an unset standard field as an empty string where the Simple reader
	 * read null, and every vault that exists holds null there (#384, decided by the maintainer)
	 */
	private static char[] unlessUnset(final String value)
	{
		return value == null || value.isEmpty() ? null : value.toCharArray();
	}

	/**
	 * The history versions of an entry, converted. The library does not attach them to the database
	 * on load, so each is attached first, until jorabin/KeePassJava2#121 is fixed
	 */
	private static List<MysticCryptEntryModelBean> historyOf(final KdbxEntry entry)
	{
		KdbxHistory history = KeePassLibraryFields.getHistory(entry);
		if (history == null || history.getEntry() == null)
		{
			return null;
		}
		List<MysticCryptEntryModelBean> versions = new ArrayList<>();
		for (KdbxEntry version : history.getEntry())
		{
			KeePassLibraryFields.attachToDatabase(version, entry.getDatabase());
			versions.add(toEntryModelBean(version));
		}
		return versions;
	}

	/**
	 * A standard property, protected when the database says that property is - which Jackson's own
	 * {@code setProperty} never does. A field the entry does not have is left as the new entry
	 * holds it, empty
	 */
	private static void setStandardProperty(final KdbxDatabase database, final KdbxEntry entry,
		final String name, final char[] value)
	{
		if (value == null)
		{
			return;
		}
		entry.setPropertyValue(name,
			valueOf(database, EntryText.asText(value), database.shouldProtect(name)));
	}

	private static PropertyValue valueOf(final KdbxDatabase database, final String value,
		final boolean isProtected)
	{
		PropertyValue.Factory<? extends PropertyValue> factory = isProtected
			? database.getPropertyValueStrategy().newProtected()
			: database.getPropertyValueStrategy().newUnprotected();
		return factory.of(value == null ? "" : value);
	}

	private static Times timesOf(final MysticCryptEntryModelBean bean, final Times fromTheLibrary)
	{
		Times times = fromTheLibrary != null ? fromTheLibrary : new Times(Instant.now());
		if (bean.getCreationTime() != null)
		{
			times.setCreationTime(bean.getCreationTime().toInstant());
		}
		if (bean.getLastAccessTime() != null)
		{
			times.setLastAccessTime(bean.getLastAccessTime().toInstant());
		}
		if (bean.getLastModificationTime() != null)
		{
			times.setLastModificationTime(bean.getLastModificationTime().toInstant());
		}
		OffsetDateTime expiryTime = expiryTimeOf(bean);
		if (expiryTime != null)
		{
			times.setExpiryTime(expiryTime.toInstant());
		}
		times.setExpires(bean.isExpirable());
		return times;
	}

	private static OffsetDateTime expiryTimeOf(final MysticCryptEntryModelBean bean)
	{
		OffsetDateTime preciseExpiryTime = bean.getPreciseExpiryTime();
		if (preciseExpiryTime != null && (bean.getExpires() == null || preciseExpiryTime
			.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate().equals(bean.getExpires())))
		{
			// the exact instant counts only while its day is the day the entry shows: the editor
			// writes the day alone, so a changed day must win over the imported instant
			return preciseExpiryTime;
		}
		if (bean.getExpires() != null)
		{
			return bean.getExpires().atStartOfDay().atOffset(ZoneOffset.UTC);
		}
		return null;
	}

	private static OffsetDateTime toOffsetDateTime(final Instant instant)
	{
		return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
	}

}
