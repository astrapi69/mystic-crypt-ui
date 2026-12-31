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
package io.github.astrapi69.mystic.crypt.action;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.JOptionPane;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;

import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;
import org.linguafranca.pwdb.kdbx.jackson.KdbxEntry;
import org.linguafranca.pwdb.kdbx.jackson.KdbxGroup;

import io.github.astrapi69.component.model.enumeration.visibility.RenderMode;
import io.github.astrapi69.design.pattern.observer.event.EventObject;
import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.ApplicationPanel;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.eventbus.ApplicationEventBus;
import io.github.astrapi69.mystic.crypt.keepass.KeePassConversionFailedException;
import io.github.astrapi69.mystic.crypt.keepass.KeePassCredentials;
import io.github.astrapi69.mystic.crypt.keepass.KeePassEntryConverter;
import io.github.astrapi69.mystic.crypt.keepass.KeePassEntryMerge;
import io.github.astrapi69.mystic.crypt.keepass.KeePassImportCause;
import io.github.astrapi69.mystic.crypt.keepass.KeePassImportRefusal;
import io.github.astrapi69.mystic.crypt.keepass.KeePassImportRefusalLog;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.mystic.crypt.keepass.MemoizedKeePassModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.SecretKeyTreeWithContentPanel;
import io.github.astrapi69.mystic.crypt.panel.keepass.ImportKeePassPanel;
import io.github.astrapi69.mystic.crypt.panel.keepass.KeePassDialogTexts;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.ui.screen.HostDialogs;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;
import io.github.astrapi69.swing.tree.factory.BaseTreeNodeFactory;

/**
 * Imports a KeePass {@code .kdbx} database into the currently open application database, under a
 * new top-level group named after the imported file. An entry whose UUID the vault already holds is
 * merged into the vault's entry instead of being added again (#1119)
 */
public class ImportKeePassDatabaseAction extends AbstractAction
{

	private static final long serialVersionUID = 1L;

	public ImportKeePassDatabaseAction(final String name)
	{
		super(name);
	}

	@Override
	public void actionPerformed(final ActionEvent e)
	{
		MysticCryptApplicationFrame instance = MysticCryptApplicationFrame.getInstance();
		if (instance.refusesBecauseTheVaultIsReadOnly())
		{
			// an import is a change to the open vault, and a read-only one takes none (#405)
			return;
		}
		ApplicationPanel applicationPanel = instance.getApplicationPanel();
		if (applicationPanel == null)
		{
			JOptionPane.showMessageDialog(instance, KeePassImportRefusal.notSignedIn(),
				KeePassImportRefusal.title(), JOptionPane.ERROR_MESSAGE);
			return;
		}
		MemoizedKeePassModelBean memoized = MemoizedKeePassModelBean
			.load(instance.getConfigurationDirectory());
		ImportKeePassPanel panel = new ImportKeePassPanel(memoized.getLastImportFilePath(),
			memoized.getLastImportKeyFilePath());
		int option = HostDialogs.selectedOption(instance, panel, JOptionPane.PLAIN_MESSAGE,
			JOptionPane.OK_CANCEL_OPTION, KeePassDialogTexts.importTitle(), panel.getTxtFile());
		if (option != JOptionPane.OK_OPTION)
		{
			return;
		}
		File file = panel.getSelectedFile();
		if (file == null)
		{
			JOptionPane.showMessageDialog(instance, KeePassImportRefusal.noFileSelected(),
				KeePassImportRefusal.title(), JOptionPane.ERROR_MESSAGE);
			return;
		}
		// remember the chosen paths regardless of whether the import below succeeds, so a wrong
		// password/key-file during development doesn't lose the already-correct file selection
		memoized.setLastImportFilePath(file.getAbsolutePath());
		memoized.setLastImportKeyFilePath(panel.getSelectedKeyFile() != null
			? panel.getSelectedKeyFile().getAbsolutePath()
			: null);
		memoized.save(instance.getConfigurationDirectory());
		KdbxCredentials credentials = null;
		try
		{
			credentials = newCredentials(panel);
			try (InputStream inputStream = new FileInputStream(file))
			{
				KdbxDatabase database = KdbxDatabase.read(credentials, inputStream);
				KeePassConversionFailedException
					.converting(() -> importDatabase(instance, applicationPanel, database));
			}
		}
		catch (Exception exception)
		{
			KeePassImportCause cause = KeePassImportCause.of(file, credentials, exception);
			KeePassImportRefusalLog.record(cause, exception);
			OwnedDialogs.tell(instance, KeePassImportRefusal.messageFor(cause),
				KeePassImportRefusal.title(), JOptionPane.ERROR_MESSAGE);
		}
	}

	private KdbxCredentials newCredentials(ImportKeePassPanel panel) throws Exception
	{
		return KeePassCredentials.of(panel.getPassword(), panel.getSelectedKeyFile());
	}

	private void importDatabase(MysticCryptApplicationFrame instance,
		ApplicationPanel applicationPanel, KdbxDatabase database)
	{
		SecretKeyTreeWithContentPanel treePanel = applicationPanel
			.getSecretKeyTreeWithContentPanel();
		// the live tree node currently displayed by the already-open tree panel - mutating this
		// (instead of a fresh copy derived from applicationModelBean.getRootTreeAsMap()) is what
		// makes the import show up without needing to reopen the database view
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = treePanel
			.getModelObject();
		importUnder(root, database.getRootGroup(), instance.getModelObject(),
			instance.getIdGenerator(), KeePassEntryConverter::toEntryModelBean);

		DefaultMutableTreeNode newRootNode = BaseTreeNodeFactory.newDefaultMutableTreeNode(root);
		// an imported tree is built by the same factory, so it needs the same correction
		SecretKeyTreeWithContentPanel.letTheModelDecideWhatIsALeaf(newRootNode);
		treePanel.getTree().setModel(new DefaultTreeModel(newRootNode, true));

		// same event the tree panel fires on its own edits: without it the Save menu item and
		// toolbar button stay disabled and the imported data cannot be saved
		ApplicationEventBus.getSaveState().fireEvent(new EventObject<>(RenderMode.EDITABLE));

		JOptionPane.showMessageDialog(instance, KeePassDialogTexts.importDone(),
			KeePassDialogTexts.importDoneTitle(), JOptionPane.INFORMATION_MESSAGE);
	}

	/**
	 * The model side of the import: converts the given KeePass root group, with every group and
	 * entry under it, into a node under the given vault root, records the changed tree in the model
	 * and marks the vault changed. No Swing type takes part, so a test drives it with an entry
	 * conversion of its own (#1208)
	 *
	 * @param root
	 *            the live root of the vault tree, the one the tree panel holds
	 * @param keePassRoot
	 *            the root group of the KeePass database
	 * @param applicationModelBean
	 *            the model of the open vault
	 * @param idGenerator
	 *            gives every new node its id
	 * @param entryConverter
	 *            converts each entry of every group
	 */
	static void importUnder(
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root,
		final KdbxGroup keePassRoot, final ApplicationModelBean applicationModelBean,
		final LongIdGenerator idGenerator,
		final Function<KdbxEntry, MysticCryptEntryModelBean> entryConverter)
	{
		// the KeePass root goes in under its own name. It used to be renamed "Imported from" and
		// the file's name, and the export then hung it under a new root of its own: every round
		// trip added a level and lost the name (#377)
		// an entry whose UUID the vault holds is merged into it and not added again (#1119): the
		// vault's entries are listed before the file is converted, and merged only once the whole
		// file converted, so a refused import changes no entry either
		Map<UUID, List<MysticCryptEntryModelBean>> inTheVault = KeePassEntryMerge.entriesById(root,
			applicationModelBean);
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> imported = KeePassTreeConverter
			.toTreeNode(keePassRoot, root, () -> {
				Long nextId = idGenerator.getNextId();
				applicationModelBean.setLastId(nextId);
				return nextId;
			}, entryConverter);
		KeePassEntryMerge.mergeInto(imported, inTheVault);

		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> updatedTreeAsMap = BaseTreeNodeTransformer
			.toKeyMap(root);
		applicationModelBean.setRootTreeAsMap(updatedTreeAsMap);
		applicationModelBean.setDirty(true);
	}

}
