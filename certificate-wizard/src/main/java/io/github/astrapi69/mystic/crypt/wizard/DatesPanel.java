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
package io.github.astrapi69.mystic.crypt.wizard;

import java.awt.event.ActionEvent;
import java.math.BigInteger;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JLabel;

import com.github.lgooddatepicker.components.DatePicker;

import io.github.astrapi69.collection.array.ArrayFactory;
import io.github.astrapi69.crypt.data.algorithm.AlgorithmExtensions;
import io.github.astrapi69.design.pattern.eventbus.GenericEventBus;
import io.github.astrapi69.design.pattern.observer.event.EventObject;
import io.github.astrapi69.design.pattern.observer.event.EventSource;
import io.github.astrapi69.design.pattern.state.wizard.model.BaseWizardStateMachineModel;
import io.github.astrapi69.design.pattern.state.wizard.model.NavigationEventState;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.secret.SecretRandom;
import io.github.astrapi69.mystic.crypt.wizard.model.CertificateInfoModel;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.model.combobox.GenericComboBoxModel;
import io.github.astrapi69.swing.model.combobox.GenericMutableComboBoxModel;
import io.github.astrapi69.swing.model.component.JMBigIntegerTextField;
import io.github.astrapi69.swing.model.component.JMComboBox;
import lombok.Getter;
import net.miginfocom.swing.MigLayout;

@Getter
public class DatesPanel extends BasePanel<BaseWizardStateMachineModel<CertificateInfoModel>>
{

	private JLabel lblHeader;
	private JLabel lblNotAfter;
	private JLabel lblNotBefore;
	private JLabel lblSerialNumber;
	private JLabel lblSignatureAlgorithm;
	private JLabel lblVersion;
	private DatePicker txtNotAfter;
	private DatePicker txtNotBefore;
	private JMBigIntegerTextField txtSerialNumber;
	private JMComboBox<Integer, GenericComboBoxModel<Integer>> cmbVersion;
	private JButton btnGenerateSerialNumber;
	private JMComboBox<String, GenericMutableComboBoxModel<String>> cmbSignatureAlgorithm;

	public DatesPanel(IModel<BaseWizardStateMachineModel<CertificateInfoModel>> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		lblHeader = new JLabel(CertificateWizardMessages
			.getString("wizard.certificate.dates.header", "Certificate Data"));
		lblNotAfter = new JLabel(CertificateWizardMessages
			.getString("wizard.certificate.dates.label.not.after", "Not After:"));
		lblNotBefore = new JLabel(CertificateWizardMessages
			.getString("wizard.certificate.dates.label.not.before", "Not Before:"));
		lblSerialNumber = new JLabel(CertificateWizardMessages
			.getString("wizard.certificate.dates.label.serial.number", "Serial Number:"));
		lblSignatureAlgorithm = new JLabel(CertificateWizardMessages.getString(
			"wizard.certificate.dates.label.signature.algorithm", "Signature Algorithm:"));
		lblVersion = new JLabel(CertificateWizardMessages
			.getString("wizard.certificate.dates.label.version", "Version:"));

		// a plain DatePicker, not a CalendarPanel: CalendarPanel is the always-visible 42-cell
		// month grid a DatePicker opens transiently in its own popup - embedding it directly took
		// far more room than a date field needs (#105)
		txtNotBefore = new DatePicker();
		txtNotAfter = new DatePicker();
		txtSerialNumber = new JMBigIntegerTextField();
		btnGenerateSerialNumber = new JButton();

		AtomicReference<String> signatureAlgorithmSelection;
		IModel<String> selectedSignatureAlgorithmModel;
		CertificateInfoModel modelObject = getModelObject().getModelObject();
		String selectedSignatureAlgorithm = modelObject.getSignatureAlgorithm();
		Set<String> signatureAlgorithms = AlgorithmExtensions.getAlgorithms("Signature");
		GenericMutableComboBoxModel<String> cmbApplicationFileModel;
		signatureAlgorithmSelection = new AtomicReference<>(selectedSignatureAlgorithm);
		selectedSignatureAlgorithmModel = LambdaModel.of(signatureAlgorithmSelection::get,
			signatureAlgorithmSelection::set);

		cmbApplicationFileModel = new GenericMutableComboBoxModel<>(signatureAlgorithms,
			selectedSignatureAlgorithm);

		cmbSignatureAlgorithm = new JMComboBox<>(cmbApplicationFileModel,
			selectedSignatureAlgorithmModel);

		GenericComboBoxModel<Integer> comboBoxModel;
		AtomicReference<Integer> versionSelection;
		IModel<Integer> selectedItemModel;
		versionSelection = new AtomicReference<>(3);
		Integer[] cmbArray = ArrayFactory.newArray(1, 3);
		comboBoxModel = new GenericComboBoxModel<>(cmbArray);
		selectedItemModel = LambdaModel.of(versionSelection::get, versionSelection::set);
		cmbVersion = new JMComboBox<>(comboBoxModel, selectedItemModel);

		cmbVersion.addActionListener(this::onChangeVersion);

		txtSerialNumber
			.setPropertyModel(LambdaModel.of(modelObject::getSerial, modelObject::setSerial));

		txtNotAfter.setDate(modelObject.getValidityModel().getNotAfter().toLocalDate());
		txtNotBefore.setDate(modelObject.getValidityModel().getNotBefore().toLocalDate());
		// the panels are model-backed like every other panel in this wizard (architecture.md): a
		// date picked here has to reach the certificate that gets built, not only the text field
		// (#105)
		txtNotBefore.addDateChangeListener(event -> {
			if (event.getNewDate() != null)
			{
				modelObject.getValidityModel().setNotBefore(
					modelObject.getValidityModel().getNotBefore().with(event.getNewDate()));
			}
		});
		txtNotAfter.addDateChangeListener(event -> {
			if (event.getNewDate() != null)
			{
				modelObject.getValidityModel().setNotAfter(
					modelObject.getValidityModel().getNotAfter().with(event.getNewDate()));
			}
		});

		btnGenerateSerialNumber.setText(CertificateWizardMessages
			.getString("wizard.certificate.dates.button.generate", "Generate"));
		btnGenerateSerialNumber.addActionListener(this::onGenerateSerialNumber);

		cmbVersion.setToolTipText(
			CertificateWizardMessages.getString("wizard.certificate.dates.tooltip.version",
				"the X.509 version - version 1 has no extensions step, version 3 adds one"));
		txtSerialNumber.setToolTipText(
			CertificateWizardMessages.getString("wizard.certificate.dates.tooltip.serial.number",
				"the certificate's unique serial number, assigned by whoever issues it"));
		btnGenerateSerialNumber.setToolTipText(CertificateWizardMessages.getString(
			"wizard.certificate.dates.tooltip.generate.serial.number",
			"fills the serial number with a fresh random value"));
		txtNotBefore.setToolTipText(
			CertificateWizardMessages.getString("wizard.certificate.dates.tooltip.not.before",
				"the date the certificate becomes valid"));
		txtNotAfter.setToolTipText(CertificateWizardMessages.getString(
			"wizard.certificate.dates.tooltip.not.after", "the date the certificate expires"));
		cmbSignatureAlgorithm.setToolTipText(CertificateWizardMessages.getString(
			"wizard.certificate.dates.tooltip.signature.algorithm",
			"the algorithm used to sign the certificate - it has to match what the private key can produce"));
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on change key
	 * size.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	@SuppressWarnings("unchecked")
	protected void onChangeVersion(final ActionEvent actionEvent)
	{
		Object item = cmbVersion.getSelectedItem();
		Integer selectedVersion = (Integer)item;
		if (selectedVersion.equals(1))
		{
			getModelObject().getCurrentState().getWizardStateInfo().setNext(false);
			updateWizardButtons();
		}
		else if (selectedVersion.equals(3))
		{
			getModelObject().getCurrentState().getWizardStateInfo().setNext(true);
			updateWizardButtons();
		}
	}

	protected void updateWizardButtons()
	{
		final EventSource<EventObject<NavigationEventState>> eventSource = GenericEventBus
			.getEventSource(NavigationEventState.class);
		eventSource.fireEvent(new EventObject<>(NavigationEventState.UPDATE));
	}

	protected void onGenerateSerialNumber(java.awt.event.ActionEvent evt)
	{
		BigInteger serialNumber = SecretRandom.certificateSerialNumber();
		CertificateInfoModel modelObject = getModelObject().getModelObject();
		modelObject.setSerial(serialNumber);
		getTxtSerialNumber().setText(serialNumber.toString());
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		setLayout(new MigLayout("", "[right][grow]", "[][][][][][]"));

		add(lblHeader, "span, align center, wrap 10");
		add(lblVersion, "cell 0 1, alignx trailing");
		add(cmbVersion, "cell 1 1, growx");

		add(lblSerialNumber, "cell 0 2, alignx trailing");
		add(txtSerialNumber, "cell 1 2, growx, split 2");
		add(btnGenerateSerialNumber, "cell 1 2");

		add(lblNotBefore, "cell 0 3, alignx trailing");
		add(txtNotBefore, "cell 1 3, growx");

		add(lblNotAfter, "cell 0 4, alignx trailing");
		add(txtNotAfter, "cell 1 4, growx");

		add(lblSignatureAlgorithm, "cell 0 5, alignx trailing");
		add(cmbSignatureAlgorithm, "cell 1 5, growx");
	}
}
