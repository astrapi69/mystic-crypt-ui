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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * A vault whose sign-in variant is undefined is not reported as saved.
 * <p>
 * {@code storeApplicationFile} writes for a password, a key file and both, and had no branch for a
 * model that says neither: it wrote nothing and then cleared the dirty flags, so the changes read
 * as saved and the close question no longer asked about them, the same shape as #424.
 */
class AVaultWithoutASignInVariantIsNotSavedTest
{

	@Test
	@DisplayName("a vault with neither password nor key file writes nothing yet reads as saved")
	void anUndefinedVariant_isReportedAsSavedToday(@TempDir File directory)
	{
		File vault = new File(directory, "undefined.mcrdb");
		ApplicationModelBean applicationModelBean = aDirtyModelWithNeitherFlag(vault);

		// PIN of the behaviour before the fix: no write, no refusal, and the flag is cleared
		ApplicationXmlFileStoreWorker.storeApplicationFile(applicationModelBean);

		assertFalse(vault.exists(), "nothing was written");
		assertFalse(applicationModelBean.isDirty(),
			"yet the changes read as saved, so the close question no longer asks");
	}

	private static ApplicationModelBean aDirtyModelWithNeitherFlag(final File vault)
	{
		List<MysticCryptEntryModelBean> entries = new ArrayList<>();
		entries.add(MysticCryptEntryModelBean.builder().title("kept".toCharArray())
			.password(TestPasswords.throwaway().toCharArray()).build());
		Map<Long, List<MysticCryptEntryModelBean>> dataOfNodes = new HashMap<>();
		dataOfNodes.put(1L, entries);
		ApplicationModelBean applicationModelBean = ApplicationModelBean.builder()
			.dataOfNodes(dataOfNodes).build();
		applicationModelBean.setDirty(true);
		applicationModelBean.setMasterPwFileModelBean(
			MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
				.masterPw(TestPasswords.throwaway().toCharArray()).withMasterPw(false)
				.withKeyFile(false).build());
		return applicationModelBean;
	}
}
