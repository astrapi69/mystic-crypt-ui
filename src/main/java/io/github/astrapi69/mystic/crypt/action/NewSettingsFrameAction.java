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

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.Serial;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.*;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.app.file.KeyFilePathsNotRemovedException;
import io.github.astrapi69.mystic.crypt.keepass.MemoizedKeePassModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.RememberedKeyFileSupport;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.settings.LookAndFeelChoice;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;
import io.github.astrapi69.mystic.crypt.settings.SettingsPanel;

/**
 * Opens the modal settings dialog (Plugins, Plugin settings and General tabs). The settings are
 * persisted to the configuration directory when the dialog is closed; plugin enable/disable state
 * is persisted by pf4j itself as it happens.
 */
public class NewSettingsFrameAction extends AbstractAction
{

	/** The Constant serialVersionUID. */
	@Serial
	private static final long serialVersionUID = 1L;

	private static final int LEAST_WIDTH = 640;

	private static final int HEIGHT = 420;

	public NewSettingsFrameAction(final String name)
	{
		super(name);
	}

	/**
	 * The title of the settings dialog
	 *
	 * @return the title
	 */
	public static String dialogTitle()
	{
		return Messages.getString("settings.dialog.title", "Settings");
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void actionPerformed(final ActionEvent e)
	{
		MysticCryptApplicationFrame frame = MysticCryptApplicationFrame.getInstance();
		MysticCryptSettings settings = LookAndFeelChoice
			.settingsForTheDialog(frame.getConfigurationDirectory());
		// a settings file that cannot be read may have said on, and the paths written then are
		// still
		// on disk: the dialog opens with the setting off, and closing it off removes them (#997)
		final AtomicBoolean remembering = new AtomicBoolean(settings.isRememberKeyFiles()
			|| MysticCryptSettings.existsButCannotBeRead(frame.getConfigurationDirectory()));
		SettingsPanel settingsPanel = new SettingsPanel(settings, frame.getPluginManager(),
			frame::refreshPluginsMenu, frame.getConfigurationDirectory(),
			frame.getModelObject().isSignedIn());

		JDialog dialog = new JDialog(frame, dialogTitle(), true);
		dialog.setName("dlgSettings");
		dialog.getContentPane().add(settingsPanel, BorderLayout.CENTER);

		// Apply takes the changes in and keeps the dialog open, so a look or a lock time can be
		// tried and changed again; Close keeps its meaning and applies too (#1002)
		JButton applyButton = new JButton(Messages.getString("settings.button.apply", "Apply"));
		applyButton.setName("btnApplySettings");
		applyButton.setToolTipText(Messages.getString("settings.tooltip.apply.button",
			"takes the changes in and keeps this dialog open"));
		applyButton.addActionListener(event -> keepAndApply(frame, settings, remembering));
		JButton closeButton = new JButton(Messages.getString("settings.button.close", "Close"));
		closeButton.setName("btnCloseSettings");
		closeButton.addActionListener(event -> {
			keepAndApply(frame, settings, remembering);
			dialog.dispose();
		});
		// closing with the window button is closing too: a setting that is silently thrown away
		// because the dialog was dismissed the other way is worse than no setting
		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		dialog.addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosing(final WindowEvent windowEvent)
			{
				keepAndApply(frame, settings, remembering);
			}
		});
		JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		south.add(applyButton);
		south.add(closeButton);
		dialog.getContentPane().add(south, BorderLayout.SOUTH);

		// packed for its width only: how wide the texts are is a matter of the language and the
		// look,
		// while the height the tables ask for is more than the dialog needs
		dialog.pack();
		dialog.setSize(Math.max(LEAST_WIDTH, dialog.getWidth()), HEIGHT);
		dialog.setLocationRelativeTo(frame);
		dialog.setVisible(true);
	}

	/**
	 * Writes the settings down and puts the frame into the view they now ask for.
	 * <p>
	 * Applying the view on every close and not only on a change is deliberate: a plugin switches
	 * the frame to the desktop view to open its window, and choosing the same value again fires no
	 * event, so without this there would be no way back to the panel view.
	 *
	 * @param frame
	 *            the application frame
	 * @param settings
	 *            the settings as the dialog left them
	 * @param remembering
	 *            whether "Remember key files" was on when the dialog opened or was last applied, or
	 *            may have been, since the settings file could not be read: the key file paths are
	 *            removed, and the user told about what stays, when it is switched off, not on every
	 *            Apply or close while it is off (#1002). Set to the setting as it now stands
	 */
	private static void keepAndApply(final MysticCryptApplicationFrame frame,
		final MysticCryptSettings settings, final AtomicBoolean remembering)
	{
		settings.save(frame.getConfigurationDirectory());
		if (remembering.get() && !settings.isRememberKeyFiles())
		{
			forgetRememberedKeyFiles(frame);
		}
		// what the next Apply or Close compares against: the setting as it now stands on disk,
		// so switching it off, applying and closing forgets the key files once (#1002)
		remembering.set(settings.isRememberKeyFiles());
		frame.applyViewMode(settings.getViewMode());
	}

	/**
	 * Removes the key file paths from the remembered sign-in and from the remembered KeePass paths
	 * at once, since the setting that keeps them was switched off (#997). A file that cannot be
	 * read or written leaves the paths on disk, and the user is told so.
	 */
	private static void forgetRememberedKeyFiles(final MysticCryptApplicationFrame frame)
	{
		File configurationDirectory = frame.getConfigurationDirectory();
		File memoizedSigninFile = new File(configurationDirectory,
			MysticCryptApplicationFrame.MEMOIZED_SIGNIN_JSON_FILENAME);
		java.util.List<String> notRemoved = new java.util.ArrayList<>();
		try
		{
			RememberedKeyFileSupport.forgetKeyFiles(memoizedSigninFile);
		}
		catch (final java.io.IOException exception)
		{
			notRemoved.add(describe(exception));
			Logger.getLogger(NewSettingsFrameAction.class.getName()).log(Level.WARNING,
				"the key file paths could not be removed from " + memoizedSigninFile, exception);
		}
		try
		{
			MemoizedKeePassModelBean.forgetKeyFiles(configurationDirectory);
		}
		catch (final java.io.IOException exception)
		{
			notRemoved.add(describe(exception));
			Logger.getLogger(NewSettingsFrameAction.class.getName()).log(Level.WARNING,
				"the key file paths could not be removed from the remembered KeePass paths",
				exception);
		}
		java.util.List<java.io.File> keptAside = RememberedKeyFileSupport
			.keptAsideCopies(configurationDirectory);
		if (notRemoved.isEmpty() && keptAside.isEmpty())
		{
			return;
		}
		String notice = noticeOf(notRemoved, keptAside);
		String title = Messages.getString("settings.general.remember.key.files.not.removed.title",
			"Key files still remembered");
		if (keptAside.isEmpty())
		{
			OwnedDialogs.tell(frame, notice, title, JOptionPane.WARNING_MESSAGE);
			return;
		}
		if (theUserAsksToDelete(frame, notice, title) && theUserConfirms(frame, keptAside))
		{
			reportTheDeletion(frame,
				RememberedKeyFileSupport.deleteKeptAsideCopies(keptAside, configurationDirectory),
				title);
		}
	}

	/**
	 * The notice about the key file paths that stay: the files they could not be removed from, and
	 * the copies kept aside as unreadable, which keep theirs
	 */
	private static String noticeOf(final java.util.List<String> notRemoved,
		final java.util.List<File> keptAside)
	{
		StringBuilder notice = new StringBuilder();
		if (!notRemoved.isEmpty())
		{
			notice
				.append(Messages.getString("settings.general.remember.key.files.not.removed",
					"The key file paths could not be removed from these files, which are left as "
						+ "they are:"))
				.append('\n').append(String.join("\n", notRemoved)).append('\n');
		}
		if (!keptAside.isEmpty())
		{
			notice.append(Messages.getString("settings.general.remember.key.files.kept.aside",
				"These copies of files that could not be read keep their key file paths, you can "
					+ "delete them:"));
			keptAside.forEach(copy -> notice.append('\n').append(copy.getAbsolutePath()));
		}
		return notice.toString().strip();
	}

	/**
	 * Shows the notice with the offer to delete the copies kept aside (#1124). Keeping them is the
	 * default, as #1082 decided: nothing is lost unless the user asks for it
	 *
	 * @return true if the user asked to delete them
	 */
	private static boolean theUserAsksToDelete(final MysticCryptApplicationFrame frame,
		final String notice, final String title)
	{
		String delete = Messages.getString("settings.general.remember.key.files.delete",
			"Delete these files");
		String keep = Messages.getString("settings.general.remember.key.files.keep", "Keep them");
		return OwnedDialogs.ask(frame, notice, title, JOptionPane.DEFAULT_OPTION,
			JOptionPane.WARNING_MESSAGE, new Object[] { delete, keep }, keep) == 0;
	}

	/**
	 * Asks once more, naming the files, because a deleted copy cannot be restored
	 *
	 * @return true if the user confirmed
	 */
	private static boolean theUserConfirms(final MysticCryptApplicationFrame frame,
		final java.util.List<File> keptAside)
	{
		StringBuilder question = new StringBuilder(
			Messages.getString("settings.general.remember.key.files.delete.question",
				"Delete these files? They cannot be restored:"));
		keptAside.forEach(copy -> question.append('\n').append(copy.getAbsolutePath()));
		return OwnedDialogs.ask(frame, question.toString(),
			Messages.getString("settings.general.remember.key.files.delete.title",
				"Delete the copies?"),
			JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null,
			null) == JOptionPane.YES_OPTION;
	}

	/** Says which copies are gone and which stay, with the reason */
	private static void reportTheDeletion(final MysticCryptApplicationFrame frame,
		final RememberedKeyFileSupport.KeptAsideDeletion deletion, final String title)
	{
		StringBuilder report = new StringBuilder();
		if (!deletion.deleted().isEmpty())
		{
			report.append(
				Messages.getString("settings.general.remember.key.files.deleted", "Deleted:"));
			deletion.deleted().forEach(copy -> report.append('\n').append(copy.getAbsolutePath()));
			report.append('\n');
		}
		if (!deletion.notDeleted().isEmpty())
		{
			report.append(Messages.getString("settings.general.remember.key.files.not.deleted",
				"Not deleted:"));
			deletion.notDeleted().forEach(refused -> report.append('\n').append(describe(refused)));
		}
		OwnedDialogs.tell(frame, report.toString().strip(), title,
			deletion.notDeleted().isEmpty()
				? JOptionPane.INFORMATION_MESSAGE
				: JOptionPane.WARNING_MESSAGE);
	}

	/** The line of the report for a copy that stays: its path and the reason */
	private static String describe(final RememberedKeyFileSupport.NotDeleted refused)
	{
		String reason = refused
			.reason() == RememberedKeyFileSupport.NotDeleted.Reason.NOT_A_KEPT_ASIDE_COPY
				? Messages.getString("settings.general.remember.key.files.reason.not.a.copy",
					"it is no longer a copy kept aside")
				: Messages.getString("settings.general.remember.key.files.reason.not.deletable",
					"it cannot be deleted") + " (" + refused.detail() + ")";
		return refused.file().getAbsolutePath() + ": " + reason;
	}

	/** The line of the notice for a file whose key file paths stay: its path and the reason */
	private static String describe(final java.io.IOException exception)
	{
		if (exception instanceof KeyFilePathsNotRemovedException notRemoved)
		{
			String reason = notRemoved
				.getReason() == KeyFilePathsNotRemovedException.Reason.UNREADABLE
					? Messages.getString("settings.general.remember.key.files.reason.unreadable",
						"the file cannot be read")
					: Messages.getString("settings.general.remember.key.files.reason.not.writable",
						"the file cannot be written");
			return notRemoved.getFile().getAbsolutePath() + ": " + reason;
		}
		return exception.getMessage();
	}
}
