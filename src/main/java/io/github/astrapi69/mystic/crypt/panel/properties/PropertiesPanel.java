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
package io.github.astrapi69.mystic.crypt.panel.properties;

import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.*;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.button.state.GenericButtonGenericJXTableStateMachine;
import io.github.astrapi69.mystic.crypt.keepass.EntryFieldNames;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.ui.screen.HostDialogs;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.table.GenericJTable;
import lombok.Getter;
import net.miginfocom.swing.MigLayout;

@Getter
public class PropertiesPanel extends BasePanel<MysticCryptEntryModelBean>
{
	@Serial
	private static final long serialVersionUID = 1L;
	GenericButtonGenericJXTableStateMachine<Map.Entry<String, String>> btnRemoveStateMachine;
	GenericButtonGenericJXTableStateMachine<Map.Entry<String, String>> btnEditStateMachine;
	private javax.swing.JButton btnAdd;
	private javax.swing.JButton btnEdit;
	private javax.swing.JButton btnRemove;
	private javax.swing.JScrollPane srcProperties;
	private GenericJTable<Map.Entry<String, String>> tblProperties;
	private ProtectedPropertiesTableModel tableModel;

	public PropertiesPanel()
	{
		this(BaseModel.of(MysticCryptEntryModelBean.builder().build()));
	}

	public PropertiesPanel(final IModel<MysticCryptEntryModelBean> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		srcProperties = new javax.swing.JScrollPane();
		btnAdd = new javax.swing.JButton();
		btnRemove = new javax.swing.JButton();
		btnEdit = new javax.swing.JButton();

		tableModel = new ProtectedPropertiesTableModel(this::isProtectedName);
		List<KeyValuePair<String, String>> properties = getModelObject().getProperties() != null
			? getModelObject().getProperties()
			: new ArrayList<>();

		properties.forEach(property -> tableModel.add(new PropertyEntry(property)));
		tblProperties = TextAsWritten.inTheCellsOf(new GenericJTable<>(getTableModel()));
		// set only single selection
		tblProperties.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

		srcProperties.setViewportView(tblProperties);


		btnRemoveStateMachine = GenericButtonGenericJXTableStateMachine.<Map.Entry<String, String>> builder()
			.button(btnRemove).component(tblProperties).build();
		btnRemoveStateMachine.onInitialize();

		btnEditStateMachine = GenericButtonGenericJXTableStateMachine.<Map.Entry<String, String>> builder()
			.button(btnEdit).component(tblProperties).build();
		btnEditStateMachine.onInitialize();

		ListSelectionModel selectionModel = tblProperties.getSelectionModel();
		selectionModel.addListSelectionListener(e -> {
			btnRemoveStateMachine.onTableSelection();
			btnEditStateMachine.onTableSelection();
		});

		btnAdd.setText(Messages.getString("entry.properties.button.add", "Add Property"));
		btnAdd.addActionListener(this::onAdd);
		btnEdit.addActionListener(this::onEdit);
		tblProperties.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(final MouseEvent mouseEvent)
			{
				if (mouseEvent.getClickCount() == 2 && mouseEvent.getButton() == MouseEvent.BUTTON1)
				{
					onEditSelected();
				}
			}
		});
		btnRemove.addActionListener(this::onRemove);

		btnRemove.setText(Messages.getString("entry.properties.button.remove", "Remove"));

		btnEdit.setText(Messages.getString("entry.properties.button.edit", "Edit"));
	}

	protected void onAdd(final ActionEvent actionEvent)
	{
		PropertiesNewEntryPanel panel = new PropertiesNewEntryPanel();
		String title = Messages.getString("dialog.new.crypt.properties.title",
			"New Property Value.");
		while (askForProperty(panel, title) == JOptionPane.OK_OPTION)
		{
			PropertyForm form = panel.getModelObject();
			if (refusesName(form.getKey(), null))
			{
				continue;
			}
			KeyValuePair<String, String> newProperty = new KeyValuePair<>(form.getKey(),
				form.getValue());
			getModelObject().getProperties().add(newProperty);
			if (form.isProtectedValue())
			{
				VaultEntryProperties.setProtected(getModelObject(), newProperty, true);
			}
			tableModel.add(new PropertyEntry(newProperty));
			return;
		}
	}

	/**
	 * Tells the person when a name would overwrite another field in a KeePass export: an empty
	 * name, one of the five standard names or a name another property of the entry has. The dialog
	 * is asked again with what was typed, so the person corrects the name instead of typing it all
	 * again (astrapi69/mystic-crypt-ui#865)
	 *
	 * @param name
	 *            the name the person typed
	 * @param edited
	 *            the property that is being renamed, which does not count as another one, or null
	 *            for a new property
	 * @return true when the name was refused
	 */
	private boolean refusesName(final String name, final KeyValuePair<String, String> edited)
	{
		List<String> namesInUse = getModelObject().getProperties().stream()
			.filter(property -> property != edited).map(KeyValuePair::getKey).toList();
		return EntryFieldNames.problemOf(name, namesInUse).map(problem -> {
			showRefusal(problem.messageFor(name));
			return true;
		}).orElse(false);
	}

	/**
	 * Tells the person why a name was refused
	 *
	 * @param message
	 *            what is wrong with the name
	 */
	protected void showRefusal(final String message)
	{
		OwnedDialogs.tell(OwnedDialogs.ownerOf(this), message,
			Messages.getString("dialog.crypt.properties.name.refused.title", "Name not possible"),
			JOptionPane.WARNING_MESSAGE);
	}

	protected void onRemove(final ActionEvent actionEvent)
	{
		getTblProperties().getSingleSelectedRowData().ifPresent(this::removeProperty);
	}

	/**
	 * Takes a property out of the table and out of the entry: the table holds a list of its own,
	 * and nothing reads it back into the entry (#808)
	 */
	private void removeProperty(final Map.Entry<String, String> property)
	{
		getTblProperties().getGenericTableModel().remove(property);
		getModelObject().getProperties().remove(((PropertyEntry)property).getPair());
	}

	protected void onEdit(final ActionEvent actionEvent)
	{
		onEditSelected();
	}

	/**
	 * Opens the selected property for editing. Pressing Edit and double clicking the row are the
	 * same thing, and a table row that answers a double click with nothing reads as broken.
	 */
	protected void onEditSelected()
	{
		getTblProperties().getSingleSelectedRowData().ifPresent(this::showEditPropertyDialog);
	}

	/**
	 * Lets the user change a property in a dialog that edits a form of it, so that Cancel leaves
	 * the entry as it was: the fields write on every keystroke (#807). OK writes the form into the
	 * row, and the row is the entry's own pair - the table copies the entry's list, not its
	 * elements. A protected value opens masked, a renamed protected property keeps its protection,
	 * and the dialog's switch sets the mark or takes it away (#1017)
	 */
	private void showEditPropertyDialog(final Map.Entry<String, String> row)
	{
		KeyValuePair<String, String> tableEntry = ((PropertyEntry)row).getPair();
		String previousName = tableEntry.getKey();
		PropertyForm form = new PropertyForm(previousName, tableEntry.getValue(),
			isProtectedName(previousName));
		PropertiesNewEntryPanel panel = new PropertiesNewEntryPanel(BaseModel.of(form));
		String title = Messages.getString("dialog.edit.crypt.properties.title",
			"Edit Property Value.");
		while (askForProperty(panel, title) == JOptionPane.OK_OPTION)
		{
			boolean renamed = !previousName.equals(form.getKey());
			if (renamed && refusesName(form.getKey(), tableEntry))
			{
				continue;
			}
			tableEntry.setKey(form.getKey());
			tableEntry.setValue(form.getValue());
			VaultEntryProperties.renamed(getModelObject(), previousName, form.getKey());
			VaultEntryProperties.setProtected(getModelObject(), tableEntry,
				form.isProtectedValue());
			getTblProperties().getGenericTableModel().fireTableDataChanged();
			return;
		}
	}

	private boolean isProtectedName(final String propertyName)
	{
		return VaultEntryProperties.protectedNamesOf(getModelObject()).contains(propertyName);
	}

	/**
	 * Shows the property dialog and waits for the answer: the one place the panel asks the user,
	 * for adding and for editing alike
	 *
	 * @param panel
	 *            the dialog's content
	 * @param title
	 *            the dialog's title
	 * @return {@link JOptionPane#OK_OPTION} or what else the dialog answered
	 */
	protected int askForProperty(final PropertiesNewEntryPanel panel, final String title)
	{
		return HostDialogs.selectedOption(PropertiesPanel.this, panel, JOptionPane.PLAIN_MESSAGE,
			JOptionPane.OK_CANCEL_OPTION, title, panel.getTxtKey());
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeGroupLayout();
	}

	/**
	 * Initialize layout.
	 */
	protected void onInitializeMigLayout()
	{
		MigLayout layout = new MigLayout();
		this.setLayout(layout);
		add(srcProperties, "wrap");

	}

	protected void onInitializeGroupLayout()
	{
		javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
		this.setLayout(layout);
		layout.setHorizontalGroup(layout
			.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addContainerGap()
				.addComponent(srcProperties, javax.swing.GroupLayout.PREFERRED_SIZE,
					javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
				.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
				.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
					.addComponent(btnAdd, javax.swing.GroupLayout.DEFAULT_SIZE,
						javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
					.addComponent(btnRemove, javax.swing.GroupLayout.Alignment.TRAILING,
						javax.swing.GroupLayout.DEFAULT_SIZE, 170, Short.MAX_VALUE)
					.addComponent(btnEdit, javax.swing.GroupLayout.DEFAULT_SIZE,
						javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
				.addContainerGap()));
		layout.setVerticalGroup(layout
			.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
			.addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
				.addContainerGap(42, Short.MAX_VALUE)
				.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
					.addComponent(srcProperties, javax.swing.GroupLayout.PREFERRED_SIZE, 172,
						javax.swing.GroupLayout.PREFERRED_SIZE)
					.addGroup(layout.createSequentialGroup().addComponent(btnAdd).addGap(18, 18, 18)
						.addComponent(btnRemove).addGap(18, 18, 18).addComponent(btnEdit)))
				.addContainerGap()));
	}

}
