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
package io.github.astrapi69.mystic.crypt.write;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * Creating a database with no master key is refused, not reported as written.
 * <p>
 * {@code ApplicationXmlFileFactory.newApplicationFile} returned null and wrote nothing when the
 * settings chose neither a password nor a key file, and {@code GuardedCreate.createOrHandOver} then
 * answered true, "the database was written".
 */
class ACreationWithoutAMasterKeyIsNotReportedAsWrittenTest
{

	@Test
	@DisplayName("a creation that names no master key writes nothing and says so")
	void aCreationWithoutAMasterKey_isHandedOverAsAFailure(@TempDir File directory)
	{
		File target = new File(directory, "no-master-key.mcrdb");
		MasterPwFileModelBean noMasterKey = MasterPwFileModelBean.builder()
			.applicationFileInfo(FileInfo.toFileInfo(target))
			.masterPw(TestPasswords.throwaway().toCharArray()).withMasterPw(false)
			.withKeyFile(false).build();
		List<RuntimeException> handedOver = new ArrayList<>();

		boolean written = GuardedCreate.createOrHandOver(noMasterKey, handedOver::add);

		assertFalse(written, "a creation that wrote nothing is not reported as written");
		assertEquals(1, handedOver.size(), "the failure is handed over");
		assertTrue(handedOver.get(0).getMessage().contains("nothing was written"),
			"and says that nothing was written: " + handedOver.get(0).getMessage());
		assertFalse(target.exists(), "nothing was written");
	}
}
