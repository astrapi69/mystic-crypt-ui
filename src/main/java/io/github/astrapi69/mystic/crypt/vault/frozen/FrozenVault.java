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
import java.util.Map;

/**
 * What the root of a vault in the xml format holds, as the releases up to 8 wrote it: the frozen
 * copy of {@code ApplicationModelBean} (#866, decided by the maintainer on 2026-12-22).
 * <p>
 * The classes of this package are what an old vault is read into, so that the application's model
 * and the libraries can move and change without an old vault noticing. A field has the name its
 * element has in the file. Nothing here is written, and nothing here changes once 9.0 writes the
 * new format; until then a field the application starts to store is added here too, which
 * {@code FrozenCopiesHoldEveryStoredFieldTest} holds. The fields are filled by the reader, which
 * calls no constructor, so a field without an element is null, false or 0.
 */
public final class FrozenVault
{
	FrozenSignIn masterPwFileModelBean;
	Map<Long, FrozenTreeNode> rootTreeAsMap;
	Map<Long, List<FrozenEntry>> dataOfNodes;
	boolean showSplash;
	boolean signedIn;
	boolean dirty;
	Long lastId;
	Integer formatVersion;
}
