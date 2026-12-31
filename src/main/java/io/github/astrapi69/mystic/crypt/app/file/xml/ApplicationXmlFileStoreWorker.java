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

import java.io.File;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;

import io.github.astrapi69.crypt.api.algorithm.AesAlgorithm;
import io.github.astrapi69.crypt.data.factory.SecretKeyFactoryExtensions;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.model.CryptModel;
import io.github.astrapi69.file.create.FileFactory;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.algorithm.MysticSymmetricAlgorithm;
import io.github.astrapi69.mystic.crypt.key.PublicKeyEncryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyGenericEncryptor;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.SignInType;
import io.github.astrapi69.mystic.crypt.pw.PasswordStringEncryptor;
import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;

public final class ApplicationXmlFileStoreWorker
{

	/**
	 * Writes the open vault to its file and marks its changes as saved - in that order, so a write
	 * that fails leaves them unsaved (#424)
	 *
	 * @param applicationModelBean
	 *            the open vault
	 * @throws RuntimeException
	 *             when the vault cannot be written, or its sign-in variant is unknown; the caller
	 *             tells the user and keeps the vault open
	 */
	public static void storeApplicationFile(ApplicationModelBean applicationModelBean)
	{
		// a vault in a newer format is not written at all (#402)
		if (VaultXmlCodec.isNewerThanThisBuild(applicationModelBean))
		{
			throw new IllegalStateException(VaultXmlCodec.whyItIsReadOnly(applicationModelBean));
		}
		MasterPwFileModelBean modelObject = applicationModelBean.getMasterPwFileModelBean();
		SignInType signInType = SignInType.toSignInType(modelObject);
		if (SignInType.UNDEFINED.equals(signInType))
		{
			// no branch below writes for this variant, and clearing the flags after a write that
			// did not happen is what #424 removed
			throw new IllegalStateException(ApplicationXmlFileFactory.UNKNOWN_SIGN_IN_VARIANT);
		}
		if (SignInType.PASSWORD_AND_PRIVATE_KEY.equals(signInType))
		{
			saveToFileWithPasswordAndPrivateKey(applicationModelBean);
		}
		else if (SignInType.PRIVATE_KEY.equals(signInType))
		{
			saveToFileWithPrivateKey(applicationModelBean);
		}
		else if (SignInType.PASSWORD.equals(signInType))
		{
			saveToFileWithPassword(applicationModelBean);
		}
		// last, and only when the write above returned: a write that throws leaves the changes
		// unsaved, because that is what they are. Clearing it first made a full disk or a
		// read-only directory look like a successful save, and the close question, which reads
		// this flag, then ended the application without asking (#424)
		applicationModelBean.setDirty(false);
		applicationModelBean.setIdentifiersAwaitASave(false);
	}

	public static File saveToFileWithPrivateKey(ApplicationModelBean applicationModelBean)
	{
		SecretKey symmetricKey;
		String xml;
		CryptModel<Cipher, SecretKey, String> symmetricKeyModel;
		PublicKeyGenericEncryptor<String> genericEncryptor;
		PublicKey publicKey;
		PublicKeyEncryptor encryptor;
		CryptModel<Cipher, PublicKey, byte[]> encryptModel;
		PrivateKey privateKey;
		byte[] encrypt;
		File applicationFile;
		MasterPwFileModelBean modelObject = applicationModelBean.getMasterPwFileModelBean();

		applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		if (modelObject.getPrivateKeyInfo() != null)
		{
			privateKey = KeyModelExtensions.toPrivateKey(modelObject.getPrivateKeyInfo());
		}
		else
		{
			File keyFile = KeyFileOnDisk.existing(modelObject.getKeyFileInfo());
			privateKey = RuntimeExceptionDecorator
				.decorate(() -> KeyFileOnDisk.readKey(keyFile, false));
		}

		publicKey = RuntimeExceptionDecorator
			.decorate(() -> PrivateKeyExtensions.generatePublicKey(privateKey));
		encryptModel = CryptModel.<Cipher, PublicKey, byte[]> builder().key(publicKey).build();
		symmetricKey = RuntimeExceptionDecorator.decorate(
			() -> SecretKeyFactoryExtensions.newSecretKey(AesAlgorithm.AES.getAlgorithm(), 128));
		symmetricKeyModel = CryptModel.<Cipher, SecretKey, String> builder().key(symmetricKey)
			.algorithm(MysticSymmetricAlgorithm.AES_GCM_NO_PADDING)
			.operationMode(Cipher.ENCRYPT_MODE).build();

		encryptor = RuntimeExceptionDecorator
			.decorate(() -> new PublicKeyEncryptor(encryptModel, symmetricKeyModel));
		genericEncryptor = new PublicKeyGenericEncryptor<>(encryptor);

		xml = throughTheCodec(applicationModelBean);

		// nothing readable goes to disk on the way: the xml is encrypted in memory and the file is
		// written once, with the result. Writing the xml first and overwriting it afterwards left
		// the whole database lying there in the clear whenever anything came in between
		encrypt = RuntimeExceptionDecorator.decorate(() -> genericEncryptor.encrypt(xml));

		RuntimeExceptionDecorator.decorate(() -> VaultFileWriter.write(applicationFile, encrypt));
		rememberTheKey(modelObject, privateKey);
		return applicationFile;
	}

	public static File saveToFileWithPasswordAndPrivateKey(
		ApplicationModelBean applicationModelBean)
	{
		PublicKeyEncryptor encryptor;
		PasswordStringEncryptor passwordStringEncryptor;
		SecretKey symmetricKey;
		PublicKeyGenericEncryptor<String> genericEncryptor;
		PrivateKey privateKey;
		CryptModel<Cipher, PublicKey, byte[]> encryptionModel;
		String xml;
		char[] masterPw;
		PublicKey publicKey;
		String encryptedJson;
		File applicationFile;
		CryptModel<Cipher, SecretKey, String> symmetricKeyModel;
		MasterPwFileModelBean modelObject = applicationModelBean.getMasterPwFileModelBean();
		refuseWithoutAMasterPassword(modelObject);
		applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		File keyFile = KeyFileOnDisk.existing(modelObject.getKeyFileInfo());
		privateKey = RuntimeExceptionDecorator.decorate(() -> KeyFileOnDisk.readKey(keyFile, true));

		masterPw = modelObject.getMasterPw();

		publicKey = RuntimeExceptionDecorator
			.decorate(() -> PrivateKeyExtensions.generatePublicKey(privateKey));
		refuseAnotherKey(modelObject, keyFile, publicKey);

		encryptionModel = CryptModel.<Cipher, PublicKey, byte[]> builder().key(publicKey).build();

		symmetricKey = RuntimeExceptionDecorator.decorate(
			() -> SecretKeyFactoryExtensions.newSecretKey(AesAlgorithm.AES.getAlgorithm(), 128));

		symmetricKeyModel = CryptModel.<Cipher, SecretKey, String> builder().key(symmetricKey)
			.algorithm(MysticSymmetricAlgorithm.AES_GCM_NO_PADDING)
			.operationMode(Cipher.ENCRYPT_MODE).build();

		encryptor = RuntimeExceptionDecorator
			.decorate(() -> new PublicKeyEncryptor(encryptionModel, symmetricKeyModel));


		genericEncryptor = new PublicKeyGenericEncryptor<>(encryptor);

		// one unwipeable copy of the master password, and one of the xml below: this path encrypts
		// through PasswordStringEncryptor, which takes a String and is a library class that is not
		// changed from this repository (#294, architecture.md)
		passwordStringEncryptor = new PasswordStringEncryptor(String.valueOf(masterPw));

		xml = throughTheCodec(applicationModelBean);

		encryptedJson = RuntimeExceptionDecorator
			.decorate(() -> passwordStringEncryptor.encrypt(xml));

		byte[] encrypt = RuntimeExceptionDecorator
			.decorate(() -> genericEncryptor.encrypt(encryptedJson));

		RuntimeExceptionDecorator.decorate(() -> VaultFileWriter.write(applicationFile, encrypt));
		rememberTheKey(modelObject, privateKey);
		return applicationFile;
	}

	/**
	 * Refuses to write a database for another key than the one it was opened or created with. The
	 * file at the path of its key file may have been replaced since: written for the key that lies
	 * there now, the database would not open any more with the key file that opened it
	 *
	 * @param credentials
	 *            the credentials to write with
	 * @param keyFile
	 *            the key file the key was read from
	 * @param publicKeyOfTheFile
	 *            the public key of the key read from it
	 */
	private static void refuseAnotherKey(final MasterPwFileModelBean credentials,
		final File keyFile, final PublicKey publicKeyOfTheFile)
	{
		if (credentials.getPrivateKeyInfo() == null)
		{
			return;
		}
		PublicKey publicKeyOfTheDatabase = RuntimeExceptionDecorator
			.decorate(() -> PrivateKeyExtensions.generatePublicKey(
				KeyModelExtensions.toPrivateKey(credentials.getPrivateKeyInfo())));
		if (!Arrays.equals(publicKeyOfTheDatabase.getEncoded(), publicKeyOfTheFile.getEncoded()))
		{
			throw KeyFileOnDisk.holdsAnotherKey(keyFile);
		}
	}

	/**
	 * Keeps the key a database was just written for where opening puts it. The lock makes the
	 * verifier from it that recognises the key file at the unlock: without it a new database, which
	 * is used without being read back, refuses its own key file after the first lock.
	 * <p>
	 * It is kept after the write and not before: a creation that failed may be tried again with
	 * another key at the same path
	 *
	 * @param credentials
	 *            the credentials the database was written with
	 * @param privateKey
	 *            the key it was written for
	 */
	private static void rememberTheKey(final MasterPwFileModelBean credentials,
		final PrivateKey privateKey)
	{
		if (credentials.getPrivateKeyInfo() == null)
		{
			credentials.setPrivateKeyInfo(KeyModelExtensions.toKeyModel(privateKey));
		}
	}

	/**
	 * The xml of the model as the two key-file paths need it: through the codec like the password
	 * path, so all three write the same format (#402), and as a String because the library
	 * encryptors on these paths take one. The characters the codec returned are overwritten; the
	 * String is the one copy these paths already kept (#294)
	 *
	 * @param applicationModelBean
	 *            the model to write
	 * @return the xml
	 */
	private static String throughTheCodec(final ApplicationModelBean applicationModelBean)
	{
		char[] characters = VaultXmlCodec.toXml(applicationModelBean);
		try
		{
			return new String(characters);
		}
		finally
		{
			SecretBuffers.wipe(characters);
		}
	}

	/**
	 * Writes the database protected by the master password alone - the format this application
	 * writes today, and the only one of the three save paths on which nothing has to become a
	 * {@link String} (#294): the xml is characters and the master password is characters, and every
	 * buffer allocated on the way is overwritten before it is dropped
	 *
	 * @param applicationModelBean
	 *            the model to write
	 * @return the file that was written
	 */
	public static File saveToFileWithPassword(ApplicationModelBean applicationModelBean)
	{
		MasterPwFileModelBean modelObject = applicationModelBean.getMasterPwFileModelBean();
		refuseWithoutAMasterPassword(modelObject);
		File applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		char[] xml = VaultXmlCodec.toXml(applicationModelBean);
		try
		{
			// straight from memory into the encrypted file: the xml is never written anywhere in
			// the clear, not even into a temporary file that is deleted afterwards - deleting is
			// not wiping, and a temporary directory is a poor place for a decrypted password
			// database
			byte[] fileContent = RuntimeExceptionDecorator
				.decorate(() -> PasswordVaultFormat.encrypt(xml, modelObject.getMasterPw()));
			RuntimeExceptionDecorator
				.decorate(() -> VaultFileWriter.write(applicationFile, fileContent));
			SecretBuffers.wipe(fileContent);
		}
		finally
		{
			SecretBuffers.wipe(xml);
		}
		return applicationFile;
	}

	/**
	 * Refuses to write anything when the credentials carry no master password.
	 * <p>
	 * A LOCKED workspace is exactly that state: locking replaces the master password with a
	 * verifier and sets the field to null (#242). Until #294 this was caught by accident, because
	 * {@code String.valueOf((char[])null)} throws - and the accident stopped being one the moment
	 * the password stopped being turned into a String. {@link javax.crypto.spec.PBEKeySpec} reads a
	 * null password as an EMPTY one, so without this guard a save while locked would write the
	 * whole database encrypted with nothing, over the file that was properly encrypted before.
	 * <p>
	 * It is a guard rather than a silent return: a save that quietly does nothing tells the person
	 * who pressed it that their changes are on disk
	 *
	 * @param credentials
	 *            the credentials to write with
	 */
	private static void refuseWithoutAMasterPassword(final MasterPwFileModelBean credentials)
	{
		if (credentials.getMasterPw() == null || credentials.getMasterPw().length == 0)
		{
			throw new IllegalStateException(
				"the database cannot be written without its master password. The workspace is "
					+ "locked, and locking does not keep the password - unlock it first");
		}
	}
}
