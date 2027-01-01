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
package io.github.astrapi69.mystic.crypt.plugin.sharing;

import java.awt.Font;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.List;
import java.util.Optional;

import javax.swing.*;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnersFile;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;
import io.github.astrapi69.swing.model.component.JMCheckBox;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMSpinner;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Tool panel for splitting a secret into shares and putting it back together.
 * <p>
 * This answers what happens to a master password if its owner cannot use it any more: the secret is
 * split so that a few of the shares are enough to rebuild it, and fewer than that reveal nothing.
 * Each share is a line of text meant to leave this machine - onto paper, into someone else's safe -
 * so each one carries a check value that catches a character mistyped while copying it back.
 * <p>
 * Every component is bound to {@link SecretSharingPanelModel}, so a button reads what the user
 * entered from the model and never out of the widgets.
 * <p>
 * The window is laid out with {@link ToolForm}, the one shape every tool window in this application
 * uses: labels in a narrow right aligned column, fields taking the width, the share list and the
 * rebuilt secret taking the height that is left, buttons under what they act on.
 */
public class SecretSharingPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** A field that shares its cell with the button that fills it from a file chooser */
	private static final String WITH_BUTTON = "growx, split 2";

	/** Something that belongs to the field above it rather than to a label of its own */
	private static final String UNDER_THE_FIELD = "skip, growx";

	/**
	 * A component that is not stretched across the window: a spinner over the range 2 to 255 is
	 * read at the width it asks for
	 */
	private static final String OWN_WIDTH = "alignx left, width pref!";

	/**
	 * The rebuilt secret takes height when the window has it, but less of it than the share list
	 * above, which is the longer text of the two
	 */
	private static final String REBUILT_AREA = "grow, pushy 40";

	private final SecretSharingPanelModel modelObject = new SecretSharingPanelModel();

	private final JMPasswordField pwdSecret = new JMPasswordField(28);
	private final JMTextField txtSecretFile = new JMTextField(34);
	private final JMCheckBox chkUseFile = new JMCheckBox(SecretSharingMessages
		.getString("sharing.use.file", "split the file instead of the secret above"));
	private final JMSpinner<Integer> spnThreshold = new JMSpinner<>(
		new SpinnerNumberModel(3, 2, 255, 1));
	private final JMSpinner<Integer> spnTotalShares = new JMSpinner<>(
		new SpinnerNumberModel(5, 2, 255, 1));
	private final JMTextArea txtShares = new JMTextArea(8, 62);
	private final JMTextArea txtRebuilt = new JMTextArea(3, 62);
	private final JMTextField txtRebuiltFile = new JMTextField(34);
	private final JLabel lblResult = TextAsWritten.label(" ");

	public SecretSharingPanel()
	{
		super(ToolForm.newLayout());

		pwdSecret.setName("pwdSecret");
		txtSecretFile.setName("txtSecretFile");
		chkUseFile.setName("chkUseFile");
		spnThreshold.setName("spnThreshold");
		spnTotalShares.setName("spnTotalShares");
		txtShares.setName("txtShares");
		txtShares.setFont(new Font("monospaced", Font.PLAIN, 12));
		txtRebuilt.setName("txtRebuilt");
		txtRebuilt.setLineWrap(true);
		txtRebuiltFile.setName("txtRebuiltFile");
		lblResult.setName("lblResult");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));

		pwdSecret.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.secret",
			"the secret to split, typed directly"));
		txtSecretFile.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.secret.file",
			"the file to split, used instead of the secret above when checked"));
		chkUseFile.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.use.file",
			"split the file above instead of the typed secret"));
		spnThreshold.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.threshold",
			"how many shares are enough to rebuild the secret - fewer than this reveal nothing"));
		spnTotalShares.setToolTipText(SecretSharingMessages
			.getString("sharing.tooltip.total.shares", "how many shares are produced in total"));
		txtShares.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.shares",
			"the shares, one per line - paste them here to rebuild the secret, or read them back "
				+ "after splitting"));
		txtRebuilt.setToolTipText(SecretSharingMessages.getString("sharing.tooltip.rebuilt",
			"the secret rebuilt from the shares"));
		txtRebuiltFile.setToolTipText(SecretSharingMessages.getString(
			"sharing.tooltip.rebuilt.file", "the file the rebuilt secret is written to"));

		// the tool starts with what the user configured in the settings dialog
		modelObject.setThreshold(SecretSharingSettingsContribution.threshold());
		modelObject.setTotalShares(SecretSharingSettingsContribution.totalShares());

		bindToModel();

		ToolForm.sized(pwdSecret);
		ToolForm.sized(txtSecretFile);
		ToolForm.sized(txtRebuiltFile);

		add(new JLabel(SecretSharingMessages.getString("sharing.label.secret", "Secret:")));
		add(pwdSecret, ToolForm.FIELD);

		add(new JLabel(SecretSharingMessages.getString("sharing.label.secret.file", "or file:")));
		add(txtSecretFile, WITH_BUTTON);
		add(button("btnBrowseSecretFile", "...", event -> onBrowseSecretFile(),
			SecretSharingMessages.getString("sharing.tooltip.browse.secret.file",
				"choose the file to split")));
		add(chkUseFile, UNDER_THE_FIELD);

		add(new JLabel(
			SecretSharingMessages.getString("sharing.label.threshold", "Shares needed:")));
		add(spnThreshold, OWN_WIDTH);
		add(new JLabel(
			SecretSharingMessages.getString("sharing.label.total.shares", "Shares produced:")));
		add(spnTotalShares, OWN_WIDTH);
		add(ToolForm.buttons(
			button("btnSplit", SecretSharingMessages.getString("sharing.button.split", "Split"),
				event -> onSplit(),
				SecretSharingMessages.getString("sharing.tooltip.split",
					"splits the secret or file above into shares - keep them apart from each "
						+ "other")),
			button("btnSaveShares",
				SecretSharingMessages.getString("sharing.button.save.shares", "Save shares"),
				event -> onSaveShares(),
				SecretSharingMessages.getString("sharing.tooltip.save.shares",
					"writes the shares to one text file for now - move each share to its own "
						+ "safe place afterward, they must not stay together"))),
			ToolForm.BUTTON_ROW);

		add(new JLabel(SecretSharingMessages.getString("sharing.label.shares", "Shares:")),
			"aligny top");
		add(ToolForm.scrolled(txtShares), "grow, push");
		add(ToolForm.buttons(button("btnCombine",
			SecretSharingMessages.getString("sharing.button.combine", "Combine"),
			event -> onCombine(),
			SecretSharingMessages.getString("sharing.tooltip.combine",
				"rebuilds the secret from the shares above")),
			button("btnLoadShares",
				SecretSharingMessages.getString("sharing.button.load.shares", "Load shares"),
				event -> onLoadShares(),
				SecretSharingMessages.getString("sharing.tooltip.load.shares",
					"reads shares from a file into the field above"))),
			ToolForm.BUTTON_ROW);

		add(new JLabel(SecretSharingMessages.getString("sharing.label.rebuilt", "Rebuilt secret:")),
			"aligny top");
		add(ToolForm.scrolled(txtRebuilt), REBUILT_AREA);
		add(new JLabel(
			SecretSharingMessages.getString("sharing.label.rebuilt.file", "Write it to:")));
		add(txtRebuiltFile, WITH_BUTTON);
		add(button("btnBrowseRebuiltFile", "...", event -> onBrowseRebuiltFile(),
			SecretSharingMessages.getString("sharing.tooltip.browse.rebuilt.file",
				"choose where to write the rebuilt secret")));
		add(ToolForm.buttons(button("btnSaveRebuilt",
			SecretSharingMessages.getString("sharing.button.save.rebuilt", "Save rebuilt secret"),
			event -> onSaveRebuilt(), SecretSharingMessages.getString(
				"sharing.tooltip.save.rebuilt", "writes the rebuilt secret to the file above"))),
			ToolForm.BUTTON_ROW);

		add(lblResult, ToolForm.RESULT_LINE);
	}

	/**
	 * Binds every component to its field in {@link SecretSharingPanelModel}: from here on an edit
	 * in the panel lands in the model, and a value set on a component is passed into the model by
	 * the component itself.
	 */
	private void bindToModel()
	{
		pwdSecret.setPropertyModel(LambdaModel.of(modelObject::getSecret, modelObject::setSecret));
		txtSecretFile.setPropertyModel(
			LambdaModel.of(modelObject::getSecretFile, modelObject::setSecretFile));
		chkUseFile
			.setPropertyModel(LambdaModel.of(modelObject::isUseFile, modelObject::setUseFile));
		spnThreshold
			.setPropertyModel(LambdaModel.of(modelObject::getThreshold, modelObject::setThreshold));
		spnTotalShares.setPropertyModel(
			LambdaModel.of(modelObject::getTotalShares, modelObject::setTotalShares));
		txtShares.setPropertyModel(LambdaModel.of(modelObject::getShares, modelObject::setShares));
		txtRebuilt.setPropertyModel(
			LambdaModel.of(modelObject::getRebuiltSecret, modelObject::setRebuiltSecret));
		txtRebuiltFile.setPropertyModel(
			LambdaModel.of(modelObject::getRebuiltFile, modelObject::setRebuiltFile));
	}

	private void onSplit()
	{
		run(SecretSharingMessages.getString("sharing.result.not.split", "not split: {0}"), () -> {
			int threshold = modelObject.getThreshold();
			int totalShares = modelObject.getTotalShares();
			byte[] secret = secret();
			try
			{
				List<String> shares = SecretSharingSupport.split(secret, threshold, totalShares);
				showShares(String.join(System.lineSeparator(), shares));
				return SecretSharingMessages.format("sharing.result.split",
					"{0} shares, {1} of them are enough - keep them apart",
					String.valueOf(totalShares), String.valueOf(threshold));
			}
			finally
			{
				SecretBuffers.wipe(secret);
			}
		});
	}

	private void onCombine()
	{
		run(SecretSharingMessages.getString("sharing.result.not.combined", "not combined: {0}"),
			() -> {
				List<String> shares = List.of(modelObject.getShares().split("\\R"));
				byte[] secret = SecretSharingSupport.combine(shares);
				try
				{
					showRebuiltSecret(new String(secret, StandardCharsets.UTF_8));
					return SecretSharingMessages.format("sharing.result.rebuilt",
						"rebuilt {0} bytes", String.valueOf(secret.length));
				}
				finally
				{
					SecretBuffers.wipe(secret);
				}
			});
	}

	private void onSaveShares()
	{
		run(SecretSharingMessages.getString("sharing.result.not.saved", "not saved: {0}"), () -> {
			if (modelObject.getShares().isBlank())
			{
				throw new IllegalArgumentException(
					SecretSharingMessages.getString("sharing.refusal.no.shares.to.save",
						"there is nothing to save - split a secret first"));
			}
			File target = requireNewFile(modelObject.getSecretFile(), ".shares.txt");
			OwnersFile.createNew(target.toPath());
			Files.writeString(target.toPath(), modelObject.getShares(), StandardCharsets.UTF_8);
			return SecretSharingMessages.format("sharing.result.shares.saved",
				"wrote the shares to {0} - they belong apart, not in one file", target.getName());
		});
	}

	private void onLoadShares()
	{
		run(SecretSharingMessages.getString("sharing.result.not.loaded", "not loaded: {0}"), () -> {
			File source = new File(modelObject.getSecretFile().trim());
			if (!source.isFile())
			{
				throw new IllegalArgumentException(SecretSharingMessages.getString(
					"sharing.refusal.no.shares.file", "choose the file the shares are in"));
			}
			showShares(Files.readString(source.toPath(), StandardCharsets.UTF_8));
			return SecretSharingMessages.format("sharing.result.shares.loaded",
				"read the shares from {0}", source.getName());
		});
	}

	private void onSaveRebuilt()
	{
		run(SecretSharingMessages.getString("sharing.result.not.saved", "not saved: {0}"), () -> {
			if (modelObject.getRebuiltSecret().isEmpty())
			{
				throw new IllegalArgumentException(
					SecretSharingMessages.getString("sharing.refusal.no.secret.to.save",
						"there is nothing to save - combine the shares first"));
			}
			String path = modelObject.getRebuiltFile().trim();
			if (path.isEmpty())
			{
				throw new IllegalArgumentException(SecretSharingMessages.getString(
					"sharing.refusal.no.rebuilt.file", "choose a file to write the secret to"));
			}
			File target = new File(path);
			if (target.exists())
			{
				throw new IllegalArgumentException(
					SecretSharingMessages.format("sharing.refusal.file.exists",
						"''{0}'' already exists - pick another name or remove it first",
						target.toString()));
			}
			OwnersFile.createNew(target.toPath());
			Files.write(target.toPath(),
				modelObject.getRebuiltSecret().getBytes(StandardCharsets.UTF_8));
			return SecretSharingMessages.format("sharing.result.rebuilt.saved",
				"wrote the secret to {0}", target.getName());
		});
	}

	private byte[] secret() throws Exception
	{
		if (modelObject.isUseFile())
		{
			File file = new File(modelObject.getSecretFile().trim());
			if (!file.isFile())
			{
				throw new IllegalArgumentException(SecretSharingMessages
					.getString("sharing.refusal.no.secret.file", "choose a file to split"));
			}
			return Files.readAllBytes(file.toPath());
		}
		char[] typed = modelObject.getSecret();
		if (typed == null || typed.length == 0)
		{
			throw new IllegalArgumentException(SecretSharingMessages
				.getString("sharing.refusal.no.secret", "there is no secret to split"));
		}
		return SecretBuffers.toUtf8(typed);
	}

	private File requireNewFile(String path, String suffix)
	{
		String chosen = path.trim();
		File target = chosen.isEmpty() ? new File("shares" + suffix) : new File(chosen + suffix);
		if (target.exists())
		{
			throw new IllegalArgumentException(
				SecretSharingMessages.format("sharing.refusal.file.exists",
					"''{0}'' already exists - pick another name or remove it first",
					target.toString()));
		}
		return target;
	}

	/** The message shown at the bottom of the panel */
	public String getResultText()
	{
		return modelObject.getResultText();
	}

	private void run(String refusal, SharingOperation operation)
	{
		try
		{
			showResult(operation.execute());
		}
		catch (Exception exception)
		{
			showResult(MessageFormat.format(refusal, message(exception)));
		}
	}

	/**
	 * Shows the given share lines: written into the model backed text area, which passes them on
	 * into the model
	 *
	 * @param shareLines
	 *            the share lines, one share per line
	 */
	private void showShares(String shareLines)
	{
		txtShares.setText(shareLines);
		txtShares.setCaretPosition(0);
	}

	/**
	 * Shows the secret that was rebuilt from the shares: written into the model backed text area,
	 * which passes it on into the model
	 *
	 * @param rebuiltSecret
	 *            the rebuilt secret
	 */
	private void showRebuiltSecret(String rebuiltSecret)
	{
		txtRebuilt.setText(rebuiltSecret);
		txtRebuilt.setCaretPosition(0);
	}

	/**
	 * Shows the given message at the bottom of the panel and keeps it in the model
	 *
	 * @param resultText
	 *            the message
	 */
	private void showResult(String resultText)
	{
		modelObject.setResultText(resultText);
		lblResult.setText(resultText);
	}

	private void onBrowseSecretFile()
	{
		chooseFile(modelObject.getSecretFile()).ifPresent(txtSecretFile::setText);
	}

	private void onBrowseRebuiltFile()
	{
		chooseFile(modelObject.getRebuiltFile()).ifPresent(txtRebuiltFile::setText);
	}

	/**
	 * Opens the file chooser, starting at the path the model already holds
	 *
	 * @param currentPath
	 *            the path the model holds, may be empty
	 * @return the absolute path of the chosen file, or empty if nothing was chosen
	 */
	private Optional<String> chooseFile(String currentPath)
	{
		JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		if (currentPath != null && !currentPath.isBlank())
		{
			fileChooser.setSelectedFile(new File(currentPath));
		}
		if (fileChooser.showDialog(this, SecretSharingMessages.getString("sharing.chooser.select",
			"Select")) == JFileChooser.APPROVE_OPTION)
		{
			return Optional.of(fileChooser.getSelectedFile().getAbsolutePath());
		}
		return Optional.empty();
	}

	private static String message(Exception exception)
	{
		return exception.getMessage() != null
			? exception.getMessage()
			: exception.getClass().getSimpleName();
	}

	@FunctionalInterface
	private interface SharingOperation
	{
		String execute() throws Exception;
	}

	private static JButton button(String name, String text, java.awt.event.ActionListener listener,
		String tooltip)
	{
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(listener);
		button.setToolTipText(tooltip);
		return button;
	}
}
