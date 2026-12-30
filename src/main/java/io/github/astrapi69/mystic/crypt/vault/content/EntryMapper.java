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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import io.github.astrapi69.collection.pair.KeySetPair;
import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * Maps one {@link MysticCryptEntryModelBean} and its history to a {@link VaultEntry}
 * (docs/vault-content-9.0.md, 4.4 and 2.6): the six character members become text, an expiry is a
 * flag and a time with the date the user set winning over a stale precise time (decision 4), the
 * icon is one index (decision 5), the properties become custom fields, the resources attachments
 * with a SHA-256 computed from the bytes, and a required time that has no value gets the rule of
 * 2.6.
 *
 * <p>
 * TODO(clarify): 2.6 gives the {@code lastModificationTime} rule for an entry only. For a history
 * version the same chain is used without the history: its own value, else its {@code creationTime},
 * else the migration time. The order of the versions is kept as the model holds it; decision 8 says
 * "oldest first" and "today's order is the order the merge builds; it is not sorted", so nothing is
 * sorted here either.
 */
final class EntryMapper
{

	private final Instant migrationTime;

	private final Supplier<UUID> idSource;

	private final ReportCollector report;

	private final AttachmentCollector attachments;

	private final Set<String> usedEntryIds = new HashSet<>();

	EntryMapper(final Instant migrationTime, final Supplier<UUID> idSource,
		final ReportCollector report, final AttachmentCollector attachments)
	{
		this.migrationTime = migrationTime;
		this.idSource = idSource;
		this.report = report;
		this.attachments = attachments;
	}

	VaultEntry map(final MysticCryptEntryModelBean bean, final String groupId, final String where)
	{
		List<EntryContent> history = new ArrayList<>();
		List<MysticCryptEntryModelBean> versions = bean.getHistory() == null
			? List.of()
			: bean.getHistory();
		for (int index = 0; index < versions.size(); index++)
		{
			history.add(version(versions.get(index), where + " history " + index));
		}
		EntryContent content = content(bean, where, history);
		Instant creation = MappingTimes.checked(bean.getCreationTime(), where + " creationTime");
		return VaultEntry.builder().id(idOf(bean)).groupId(groupId)
			.lastMoveTime(creation != null ? creation : migrationTime).content(content)
			.history(history).build();
	}

	private String idOf(final MysticCryptEntryModelBean bean)
	{
		if (bean.getId() != null && usedEntryIds.add(bean.getId().toString()))
		{
			return bean.getId().toString();
		}
		if (bean.getId() != null)
		{
			report.duplicateEntryIdRenewed();
		}
		String fresh = idSource.get().toString();
		while (!usedEntryIds.add(fresh))
		{
			fresh = idSource.get().toString();
		}
		return fresh;
	}

	private EntryContent version(final MysticCryptEntryModelBean bean, final String where)
	{
		return content(bean, where, List.of());
	}

	private EntryContent content(final MysticCryptEntryModelBean bean, final String where,
		final List<EntryContent> history)
	{
		if (isFilled(bean.getDateTimesOfModification()))
		{
			KeySetPair<String, OffsetDateTime> pair = bean.getDateTimesOfModification();
			throw new VaultMappingException(where + " holds dateTimesOfModification (key "
				+ (pair.getKey() == null ? "unset" : "set") + ", "
				+ (pair.getValues() == null ? 0 : pair.getValues().size()) + " values), which the "
				+ "9.0 document does not carry; the migration is refused");
		}
		Instant creation = MappingTimes.checked(bean.getCreationTime(), where + " creationTime");
		Instant expiry = expiryOf(bean, where);
		return EntryContent.builder().title(attachments.copyOf(bean.getTitle()))
			.userName(nonEmptyText(bean.getUserName()))
			.password(attachments.copyOf(bean.getPassword())).url(attachments.copyOf(bean.getUrl()))
			.notes(attachments.copyOf(bean.getNotes())).iconIndex(iconIndexOf(bean))
			.expires(bean.isExpirable() ? Boolean.TRUE : null).expiryTime(expiry)
			.creationTime(creation)
			.lastAccessTime(
				MappingTimes.checked(bean.getLastAccessTime(), where + " lastAccessTime"))
			.lastModificationTime(requiredModificationOf(bean,
				history.stream().map(EntryContent::lastModificationTime).toList(), migrationTime,
				where))
			.customFields(customFieldsOf(bean, where)).attachmentIds(attachmentIdsOf(bean, where))
			.build();
	}

	/**
	 * The modification time the document requires of an entry or a version (2.6): its own, else the
	 * newest of its versions, else its creation time, else the clock of the run.
	 *
	 * @param bean
	 *            the entry or the version
	 * @param versions
	 *            the modification times of the versions of an entry, empty for a version
	 * @param migrationTime
	 *            the clock of the run
	 * @param where
	 *            names the entry in a refusal
	 * @return the time, never null
	 */
	static Instant requiredModificationOf(final MysticCryptEntryModelBean bean,
		final List<Instant> versions, final Instant migrationTime, final String where)
	{
		Instant own = MappingTimes.checked(bean.getLastModificationTime(),
			where + " lastModificationTime");
		if (own != null)
		{
			return own;
		}
		if (!versions.isEmpty())
		{
			return Collections.max(versions);
		}
		Instant creation = MappingTimes.checked(bean.getCreationTime(), where + " creationTime");
		return creation != null ? creation : migrationTime;
	}

	private Instant expiryOf(final MysticCryptEntryModelBean bean, final String where)
	{
		LocalDate day = bean.getExpires();
		OffsetDateTime precise = bean.getPreciseExpiryTime();
		if (!bean.isExpirable())
		{
			if (day != null || precise != null)
			{
				report.expiryDateDropped();
			}
			return null;
		}
		if (precise != null && (day == null
			|| precise.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate().equals(day)))
		{
			return MappingTimes.checked(precise, where + " expiry time");
		}
		return day == null
			? null
			: MappingTimes.checked(day.atStartOfDay().toInstant(ZoneOffset.UTC),
				where + " expiry date");
	}

	private Integer iconIndexOf(final MysticCryptEntryModelBean bean)
	{
		if (bean.getKeePassIconIndex() != null)
		{
			return validIndex(bean.getKeePassIconIndex());
		}
		if (bean.getIcon() != null && !bean.getIcon().isBlank())
		{
			return validIndex(KeePassIcons.indexOfPath(bean.getIcon()));
		}
		return null;
	}

	private Integer validIndex(final Integer index)
	{
		if (index == null || index < 0 || index > KeePassIcons.HIGHEST_INDEX)
		{
			report.iconDropped();
			return null;
		}
		return index;
	}

	private static List<CustomField> customFieldsOf(final MysticCryptEntryModelBean bean,
		final String where)
	{
		List<CustomField> fields = new ArrayList<>();
		if (bean.getProperties() == null)
		{
			return fields;
		}
		Set<String> protectedKeys = bean.getProtectedPropertyKeys();
		for (KeyValuePair<String, String> property : bean.getProperties())
		{
			if (property == null)
			{
				throw new VaultMappingException(
					where + " holds an empty property slot; the " + "migration is refused");
			}
			String name = property.getKey() == null ? "" : property.getKey();
			fields.add(CustomField.builder().name(name)
				.value(property.getValue() == null ? "" : property.getValue())
				.protectedValue(protectedKeys != null && protectedKeys.contains(name)).build());
		}
		return fields;
	}

	private List<String> attachmentIdsOf(final MysticCryptEntryModelBean bean, final String where)
	{
		List<String> ids = new ArrayList<>();
		if (bean.getResources() == null)
		{
			return ids;
		}
		for (FileContentInfo file : bean.getResources())
		{
			if (file == null)
			{
				throw new VaultMappingException(
					where + " holds an empty attachment slot; the " + "migration is refused");
			}
			ids.add(attachments.add(file));
		}
		return ids;
	}

	private static boolean isFilled(final KeySetPair<String, OffsetDateTime> pair)
	{
		return pair != null
			&& (pair.getKey() != null || pair.getValues() != null && !pair.getValues().isEmpty());
	}

	private char[] nonEmptyText(final char[] characters)
	{
		return characters == null || characters.length == 0 ? null : attachments.copyOf(characters);
	}
}
