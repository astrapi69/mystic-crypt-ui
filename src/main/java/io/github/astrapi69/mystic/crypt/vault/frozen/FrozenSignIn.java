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
package io.github.astrapi69.mystic.crypt.vault.frozen;

import java.util.List;

/**
 * The sign-in data an old vault holds about itself, the frozen copy of
 * {@code MasterPwFileModelBean}: opening takes over how the vault is protected from here. The
 * master password that 7.x and 8 wrote into the file, and the key that 8 and 8.1.1 wrote into it,
 * have no field on purpose: their elements are skipped, as the application's own reader skips them
 */
final class FrozenSignIn
{
	FrozenFile applicationFileInfo;
	String selectedApplicationFilePath;
	List<String> applicationFilePaths;
	FrozenFile keyFileInfo;
	String selectedKeyFilePath;
	List<String> keyFilePaths;
	int minPasswordLength;
	boolean showMasterPw;
	boolean withKeyFile;
	boolean newApplicationFile;
	boolean withMasterPw;
}
