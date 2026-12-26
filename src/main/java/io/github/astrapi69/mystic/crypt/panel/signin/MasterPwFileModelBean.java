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
package io.github.astrapi69.mystic.crypt.panel.signin;

import java.io.File;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.astrapi69.collection.list.ListFactory;
import io.github.astrapi69.collection.set.SetFactory;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.lock.KeyFileVerifier;
import io.github.astrapi69.mystic.crypt.lock.MasterPasswordVerifier;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import lombok.extern.java.Log;

/**
 * The bean class {@link MasterPwFileModelBean} is for holding the sign in data
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder(toBuilder = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Log
public class MasterPwFileModelBean implements Serializable
{
	/** The Constant serialVersionUID. */
	@Serial
	private static final long serialVersionUID = 1L;

	/** The encrypted data file for the application. */
	/** The application file info for create the application file object */
	FileInfo applicationFileInfo;

	/** The currently selected key file path */
	String selectedApplicationFilePath;

	/**
	 * The application file paths for the combo box, excluded from the identity for the reason given
	 * on {@link #keyFilePaths}
	 */
	@Builder.Default
	@EqualsAndHashCode.Exclude
	List<String> applicationFilePaths = ListFactory.newArrayList("");

	/**
	 * The model for the private key, transient for the same reason as the master password (#350).
	 * <p>
	 * It used to be serialized like any other property, so the encoded private key was written into
	 * the vault payload on every save. A key file usually protects more than the one database, and
	 * copying it inside spreads a credential the user keeps deliberately separate; a vault opened
	 * with a key and later saved with a password put that key behind a passphrase it was chosen to
	 * be independent of.
	 * <p>
	 * Nothing needs the stored copy: the key comes from the key file picked at sign-in, and
	 * {@code ApplicationXmlFileReader} puts it on the model from there on both key paths. A
	 * database written before this carries the element still, and XStream skips it on the way in.
	 */
	@ToString.Exclude
	transient KeyModel privateKeyInfo;

	/** The key file info for create the key file object */
	FileInfo keyFileInfo;

	/** The currently selected key file path */
	String selectedKeyFilePath;

	/**
	 * The key file paths for the combo box.
	 * <p>
	 * Left out of the identity of this bean on purpose: the dialog that holds the bean chains its
	 * own hash code into it, and whatever hashes a window may do so from a thread that is not the
	 * one filling this list, which walked a list while it grew.
	 */
	@Builder.Default
	@EqualsAndHashCode.Exclude
	List<String> keyFilePaths = ListFactory.newArrayList("");

	/**
	 * The master password char array.
	 * <p>
	 * Transient on purpose: this bean is serialized into the database it protects, and a database
	 * has no business carrying the password that opens it. Every decrypted copy would carry the
	 * credential along with the data. It is held for the length of the session and comes from the
	 * sign-in dialog, not from the file.
	 */
	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	transient char[] masterPw;

	/** The repeat of the master password char array, transient for the same reason as masterPw. */
	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	transient char[] repeatPw;

	/**
	 * Takes the key file the user chose, or none. The key in memory goes with it, since it belongs
	 * to an earlier choice and both the writer and the reader of a database prefer it to the file:
	 * a database made that way is written with a key the chosen file does not hold, and the next
	 * start refuses the file
	 *
	 * @param chosenKeyFile
	 *            the chosen key file, or null when none is chosen
	 */
	public void chooseKeyFile(final File chosenKeyFile)
	{
		keyFileInfo = chosenKeyFile == null ? null : FileInfo.toFileInfo(chosenKeyFile);
		privateKeyInfo = null;
	}

	/**
	 * Replaces the master password, overwriting the array it replaces first.
	 * <p>
	 * Hand-written rather than left to {@code @Data}'s generated setter, because every one of the
	 * three panels that bind a password field to this bean calls this on every keystroke -
	 * {@link javax.swing.JPasswordField#getPassword()} hands out a fresh array each time - and the
	 * plain replacement left every array before the last one on the heap, un-wiped, the longest
	 * being the password minus its final character (#351). Centralizing the wipe here, rather than
	 * repeating it at each of the three call sites, is what keeps a future caller from
	 * reintroducing the same gap by hand.
	 * <p>
	 * The skip condition is CONTENT equality, not reference equality, and the difference is not
	 * academic: {@code NewMasterPwFilePanel.onGeneratePassword} sets this directly with a local
	 * array, then calls {@code txtMasterPw.setText(...)} with the same characters - which re-enters
	 * through the field's own document listener, which reads a FRESH array back out of the field
	 * (same characters, a different object) and calls this again before the method's local variable
	 * is done being used for the repeat field and the clipboard. A reference check does not
	 * recognise that second call as a no-op, wipes the first array while the caller still holds and
	 * still needs it, and corrupted the repeat field in the running application (measured: it
	 * blanked to spaces). Comparing content instead treats an equal-content replacement as nothing
	 * to erase, which is what it actually is - the value did not change, only which array holds it.
	 *
	 * @param masterPw
	 *            the new master password, or null to clear it
	 */
	public void setMasterPw(final char[] masterPw)
	{
		if (!java.util.Arrays.equals(this.masterPw, masterPw))
		{
			io.github.astrapi69.mystic.crypt.secret.SecretBuffers.wipe(this.masterPw);
		}
		this.masterPw = masterPw;
	}

	/**
	 * Replaces the repeat of the master password, overwriting the array it replaces first, for the
	 * same reason and on the same condition as {@link #setMasterPw(char[])}: "Create your master
	 * key" binds its repeat field here on every keystroke (#879)
	 *
	 * @param repeatPw
	 *            the new repeat, or null to clear it
	 */
	public void setRepeatPw(final char[] repeatPw)
	{
		if (!java.util.Arrays.equals(this.repeatPw, repeatPw))
		{
			io.github.astrapi69.mystic.crypt.secret.SecretBuffers.wipe(this.repeatPw);
		}
		this.repeatPw = repeatPw;
	}

	/**
	 * What is kept instead of {@link #masterPw} while the workspace is locked: enough to recognise
	 * the password when it is typed again, not enough to be it (#242). Set when locking, dropped
	 * when unlocking, and transient for the same reason as the password itself.
	 */
	transient MasterPasswordVerifier lockVerifier;

	/**
	 * What is kept instead of {@link #privateKeyInfo} while the workspace is locked: a salted
	 * digest of the key, enough to recognise it when the key file is read from the disk again at
	 * unlock, not enough to be it (#880). Set when locking a database opened with a key file,
	 * dropped when unlocking, and transient for the same reason as the key itself.
	 */
	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	transient KeyFileVerifier keyFileLockVerifier;

	/**
	 * What the remembered sign-in knows about each database, by the path of the database (#997).
	 * Transient: it comes from {@code memoizedSignin.json}, and a database has no business carrying
	 * the list of the others.
	 */
	@ToString.Exclude
	@EqualsAndHashCode.Exclude
	transient Map<String, DatabaseSignInChoice> choicesByDatabase;

	/** The minimum length for the password. */
	int minPasswordLength;

	/** The flag if the master password is displayed in plain text. */
	boolean showMasterPw;

	/** The flag if the key file will be used in the authentication. */
	boolean withKeyFile;

	/** The flag if the a new application file will be created. */
	boolean newApplicationFile;

	/** The flag if the master password will be used in the authentication. */
	boolean withMasterPw;

	public void merge(final @NonNull MemoizedSigninModelBean memoizedSigninModelBean)
	{
		setKeyFilePaths(memoizedSigninModelBean.getKeyFilePaths());
		setSelectedKeyFilePath(memoizedSigninModelBean.getSelectedKeyFilePath());
		setApplicationFilePaths(memoizedSigninModelBean.getApplicationFilePaths());
		setSelectedApplicationFilePath(memoizedSigninModelBean.getSelectedApplicationFilePath());
		setWithMasterPw(memoizedSigninModelBean.isWithMasterPw());
		setWithKeyFile(memoizedSigninModelBean.isWithKeyFile());
		setChoicesByDatabase(memoizedSigninModelBean.getChoicesByDatabase());
	}

	/**
	 * Takes over the databases and key files the given model remembers, after this model's own and
	 * without duplicates. The "New..." dialog builds its model without them, and the sign-in that
	 * follows writes this model's lists to the remembered sign-in, which lost every database
	 * remembered before
	 *
	 * @param remembering
	 *            the model whose remembered paths stay
	 */
	public void keepTheRememberedPathsOf(final @NonNull MasterPwFileModelBean remembering)
	{
		setApplicationFilePaths(
			union(getApplicationFilePaths(), remembering.getApplicationFilePaths()));
		setKeyFilePaths(union(getKeyFilePaths(), remembering.getKeyFilePaths()));
	}

	private static List<String> union(final List<String> own, final List<String> other)
	{
		java.util.Set<String> all = new java.util.LinkedHashSet<>();
		if (own != null)
		{
			all.addAll(own);
		}
		if (other != null)
		{
			all.addAll(other);
		}
		return ListFactory.newArrayList(all);
	}

	public MemoizedSigninModelBean toMemoizedSigninModelBean(MasterPwFileModelBean modelObject)
	{
		Set<String> keyFilePathSet = SetFactory.newHashSet(this.keyFilePaths);
		keyFilePathSet.addAll(modelObject.getKeyFilePaths());
		Set<String> applicationFilePathSet = SetFactory.newHashSet(this.applicationFilePaths);
		applicationFilePathSet.addAll(modelObject.getApplicationFilePaths());
		return MemoizedSigninModelBean.builder()
			.keyFilePaths(ListFactory.newArrayList(keyFilePathSet))
			.selectedKeyFilePath(this.selectedKeyFilePath)
			.applicationFilePaths(ListFactory.newArrayList(applicationFilePathSet))
			.selectedApplicationFilePath(this.selectedApplicationFilePath)
			.withMasterPw(this.withMasterPw).withKeyFile(this.withKeyFile).build();
	}
}
