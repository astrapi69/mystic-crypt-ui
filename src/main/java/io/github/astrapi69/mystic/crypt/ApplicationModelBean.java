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
package io.github.astrapi69.mystic.crypt;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.FieldDefaults;

/**
 * The class {@link ApplicationModelBean} holds application-specific data
 */
@Getter
@Setter
@EqualsAndHashCode
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ApplicationModelBean implements Serializable
{
	/** The Constant serialVersionUID. */
	private static final long serialVersionUID = 1L;
	@ToString.Exclude
	MasterPwFileModelBean masterPwFileModelBean;
	Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> rootTreeAsMap;

	/**
	 * map for the data from the nodes
	 */
	Map<Long, List<MysticCryptEntryModelBean>> dataOfNodes;
	boolean showSplash;
	boolean signedIn;
	/** The flag that indicated that the application model changed */
	boolean dirty;

	/**
	 * Whether opening the vault gave entries identifiers that are not in its file yet (#1118).
	 * Opening does not mark the vault as changed (#272), so until the next save the same entry gets
	 * another identifier at every open; whatever hands identifiers on, such as the export of chosen
	 * entries that a recipient merges by identifier, saves first.
	 * <p>
	 * {@code transient}, so it never reaches the vault's file: the file format stays as it is, and
	 * an element an older release does not know makes that release refuse the whole vault (#402)
	 */
	transient boolean identifiersAwaitASave;
	Long lastId;

	/**
	 * The format version the vault was written in, {@code null} for every vault written before the
	 * version existed (up to and including 8.5.1).
	 * <p>
	 * Written as an ATTRIBUTE of the root element by {@code VaultXmlCodec}, never as an element:
	 * the 8.5 reader was measured to pass over an unknown attribute and to refuse the whole vault
	 * for an unknown element, reporting it as a wrong password (#402)
	 */
	Integer formatVersion;

	/**
	 * The version of the container the vault was read from, as in {@code 9.0} (#866), {@code null}
	 * for a vault whose content is xml. This version of the application writes no container, so a
	 * vault that has one is read-only ({@code ReadOnlyVault}).
	 * <p>
	 * {@code transient}: it says what the file is, and the xml of a vault is no container
	 */
	transient String containerVersion;
}
