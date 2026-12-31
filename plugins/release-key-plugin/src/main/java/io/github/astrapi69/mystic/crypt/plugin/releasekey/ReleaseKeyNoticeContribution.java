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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNoticeContribution;

/**
 * Says after a database was opened that the release key is about to expire (#642). Only the key the
 * settings name is looked at: without one no GnuPG home is read, since nobody asked for it.
 */
@Extension
public class ReleaseKeyNoticeContribution implements PluginNoticeContribution
{

	@Override
	public List<PluginNotice> noticesFor(final HostWindow hostWindow)
	{
		String releaseKey = ReleaseKeySettingsContribution.releaseKey();
		int days = ReleaseKeySettingsContribution.expiryWarningDays();
		if (releaseKey.isBlank() || days == 0)
		{
			return List.of();
		}
		return ExpiryWarning
			.of(ReleaseKeyStatus.read(ReleaseKeySettingsContribution.gnuPgHome(), releaseKey), days,
				LocalDate.now(ZoneOffset.UTC))
			.map(sentence -> new PluginNotice(sentence,
				ReleaseKeyMessages.getString("releasekey.expiry.button.show", "Show the Key"),
				() -> ReleaseKeyMenuContribution.openTheStatus(hostWindow)))
			.stream().toList();
	}
}
