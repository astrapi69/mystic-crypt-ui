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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.Security;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/**
 * The readable database must never reach the disk.
 * <p>
 * Saving with a key file used to write the xml to the database file first and overwrite it with the
 * encrypted bytes immediately afterwards. Anything that came between - a crash, a full disk, a
 * backup tool reading the file at that moment - got the whole database as readable xml under the
 * name of an encrypted one.
 * <p>
 * Watching for that window from the outside is a race. This test removes the race by letting the
 * flight recorder of the JDK write down every write to a file: when the save has written exactly as
 * many bytes as the finished database has, and that database is encrypted, nothing readable was
 * written before it, under whatever name.
 */
class CleartextIsNeverWrittenTest
{

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@Test
	@DisplayName("all that a key file save writes to the disk is the encrypted database")
	void allThatIsWrittenIsTheEncryptedDatabase(@TempDir File directory, @TempDir Path recordings)
		throws Exception
	{
		File vault = new File(directory, "watched.mcrdb");
		KeyPair keyPair = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
		ApplicationModelBean applicationModelBean = ApplicationModelBean.builder()
			.masterPwFileModelBean(
				MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vault))
					.selectedApplicationFilePath(vault.getAbsolutePath())
					.privateKeyInfo(KeyModelExtensions.toKeyModel(keyPair.getPrivate()))
					.withMasterPw(false).withKeyFile(true).build())
			.build();

		Map<String, Long> bytesWritten = bytesWrittenByFile(recordings.resolve("save.jfr"),
			() -> ApplicationXmlFileStoreWorker.saveToFileWithPrivateKey(applicationModelBean));

		byte[] database = Files.readAllBytes(vault.toPath());
		assertTrue(database.length > 0, "the save left an empty database");
		assertEquals(
			Map.of(vault.getAbsolutePath() + VaultFileWriter.WORK_IN_PROGRESS_SUFFIX,
				(long)database.length),
			bytesWritten, "the save wrote something else than the database it left");
		String readable = new String(database, StandardCharsets.UTF_8);
		assertFalse(
			readable.contains("masterPwFileModelBean") || readable.contains("applicationFileInfo")
				|| readable.contains("<io.github.astrapi69"),
			"the database is readable: " + readable.substring(0, Math.min(120, readable.length())));
	}

	/**
	 * How many bytes the current thread writes to each file while the action runs. A write without
	 * a path goes to the console, where the log of the tests is
	 */
	private static Map<String, Long> bytesWrittenByFile(final Path recordingFile,
		final Runnable action) throws IOException
	{
		try (Recording recording = new Recording())
		{
			recording.enable("jdk.FileWrite").withThreshold(Duration.ZERO).with("throttle", "off");
			recording.start();
			action.run();
			recording.stop();
			recording.dump(recordingFile);
		}
		Map<String, Long> bytesWritten = new TreeMap<>();
		for (RecordedEvent write : RecordingFile.readAllEvents(recordingFile))
		{
			String path = write.getString("path");
			if (path != null
				&& write.getThread().getJavaThreadId() == Thread.currentThread().threadId())
			{
				bytesWritten.merge(path, write.getLong("bytesWritten"), Long::sum);
			}
		}
		return bytesWritten;
	}
}
