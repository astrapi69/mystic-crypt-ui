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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.TimeZone;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.SampleVaults;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The dialog "Edit Crypt Entry" shows the times of an entry as the clock of this computer shows
 * them. A KeePass import brings them in UTC, and the dialog showed them like that, hours away from
 * the time KeePass itself shows for the same entry
 */
class AnEntryShowsItsTimesInTheZoneOfThisComputerUiTest extends AbstractUiTest
{

	private static final String GROUP = "mykeys";

	private TimeZone zoneOfThisComputer;

	@BeforeEach
	void useAZoneAwayFromUtc()
	{
		zoneOfThisComputer = TimeZone.getDefault();
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));
	}

	@AfterEach
	void restoreTheZone()
	{
		TimeZone.setDefault(zoneOfThisComputer);
	}

	@Test
	@DisplayName("the times of an entry, stored in UTC, are shown in the time zone of the computer")
	void theTimes_areShownInTheZoneOfTheComputer() throws Exception
	{
		String password = TestPasswords.throwaway();
		ApplicationModelBean model = SampleVaults.aVaultWith(entry -> {
		});
		MysticCryptEntryModelBean entry = entriesOf(model, GROUP).getFirst();
		entry.setCreationTime(OffsetDateTime.parse("2024-01-15T10:30Z"));
		entry.setLastAccessTime(OffsetDateTime.parse("2024-02-15T16:00Z"));
		entry.setLastModificationTime(OffsetDateTime.parse("2024-02-14T23:59Z"));
		entry.setPreciseExpiryTime(OffsetDateTime.parse("2030-12-31T15:00Z"));
		File vault = SampleVaults.save(model, tempHome, password.toCharArray());
		ApplicationSteps application = signInWithExistingDatabase(vault, password);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRowByName(frame, GROUP).selectEntryRowByTitle(frame, "the mail");

		EditCryptEntrySteps dialog = application.openTheEditDialog(frame);
		String created = dialog.shownIn("txtCreated");
		String lastAccessed = dialog.shownIn("txtLastAccessed");
		String lastModified = dialog.shownIn("txtLastModified");
		String preciseExpiry = dialog.shownIn("txtPreciseExpiry");
		dialog.cancel();

		assertEquals("2024-01-15 19:30 +09:00", created);
		assertEquals("2024-02-16 01:00 +09:00", lastAccessed);
		assertEquals("2024-02-15 08:59 +09:00", lastModified);
		assertEquals("2031-01-01 00:00 +09:00", preciseExpiry);
	}

	private static List<MysticCryptEntryModelBean> entriesOf(final ApplicationModelBean model,
		final String group)
	{
		return model.getRootTreeAsMap().values().stream()
			.filter(node -> group.equals(node.getValue().getName())).findFirst().orElseThrow()
			.getValue().getDefaultContent();
	}
}
