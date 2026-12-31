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
package io.github.astrapi69.mystic.crypt.settings;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;

import org.pf4j.PluginManager;
import org.pf4j.PluginState;
import org.pf4j.PluginWrapper;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.plugin.InvalidPluginZipException;
import io.github.astrapi69.mystic.crypt.plugin.PluginApiVersion;
import io.github.astrapi69.mystic.crypt.plugin.PluginArchives;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipAdmission;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipInstallation;
import io.github.astrapi69.mystic.crypt.plugin.VerifiedPluginManager;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;

/**
 * The "Plugins" tab of the settings dialog: lists the installed pf4j plugins with their id, version
 * and state and lets the user enable, disable and install plugins. Enable/disable state is
 * persisted by pf4j itself (a {@code disabled.txt} in the plugins directory), so it survives
 * restarts.
 */
public class PluginsSettingsPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private final transient PluginManager pluginManager;
	private final transient Runnable onPluginsChanged;
	private final PluginTableModel tableModel;
	private final JTable pluginTable;

	public PluginsSettingsPanel(PluginManager pluginManager, Runnable onPluginsChanged)
	{
		super(new BorderLayout(4, 4));
		this.pluginManager = pluginManager;
		this.onPluginsChanged = onPluginsChanged;

		this.tableModel = new PluginTableModel(pluginManager.getPlugins(), reportOf(pluginManager));
		this.pluginTable = TextAsWritten.inTheCellsOf(new JTable(tableModel));
		this.pluginTable.setName("tblPlugins");
		this.pluginTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		add(new JScrollPane(pluginTable), BorderLayout.CENTER);

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
		buttons.add(button("btnEnablePlugin",
			Messages.getString("settings.plugins.button.enable", "Enable"), e -> enableSelected(),
			Messages.getString("settings.plugins.tooltip.enable.button",
				"enables and starts the selected plugin")));
		buttons.add(button("btnDisablePlugin",
			Messages.getString("settings.plugins.button.disable", "Disable"),
			e -> disableSelected(), Messages.getString("settings.plugins.tooltip.disable.button",
				"disables the selected plugin")));
		buttons.add(button("btnInstallPlugin",
			Messages.getString("settings.plugins.button.install", "Install from Zip..."),
			e -> installFromZip(), Messages.getString("settings.plugins.tooltip.install.button",
				"installs a zip file as a new plugin and starts it - only install plugins from sources you trust, a plugin runs with the same access as the application")));
		buttons.add(button("btnOpenPluginsFolder",
			Messages.getString("settings.plugins.button.open.folder", "Open plugins folder"),
			e -> openPluginsFolder(),
			Messages.getString("settings.plugins.tooltip.open.folder.button",
				"opens the folder your own plugins are installed in")));
		buttons.add(button("btnRefreshPlugins",
			Messages.getString("settings.plugins.button.refresh", "Refresh"), e -> refresh(),
			Messages.getString("settings.plugins.tooltip.refresh.button",
				"re-reads the plugin list")));
		add(buttons, BorderLayout.SOUTH);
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

	private PluginWrapper getSelectedPlugin()
	{
		int row = pluginTable.getSelectedRow();
		return row < 0 ? null : tableModel.getPluginAt(row);
	}

	private void enableSelected()
	{
		PluginWrapper selected = getSelectedPlugin();
		if (selected != null)
		{
			String pluginId = selected.getPluginId();
			pluginManager.enablePlugin(pluginId);
			pluginManager.startPlugin(pluginId);
			refresh();
			onPluginsChanged.run();
		}
	}

	private void disableSelected()
	{
		PluginWrapper selected = getSelectedPlugin();
		if (selected != null)
		{
			pluginManager.disablePlugin(selected.getPluginId());
			refresh();
			onPluginsChanged.run();
		}
	}

	/** The chooser of the install: plugin zips only */
	static JFileChooser zipChooser()
	{
		JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		fileChooser.setDialogTitle(Messages.getString("settings.plugins.install.chooser.title",
			"Choose a plugin zip to install"));
		fileChooser.setAcceptAllFileFilterUsed(false);
		fileChooser.setFileFilter(new FileNameExtensionFilter(Messages.getString(
			"settings.plugins.install.chooser.filter", "Plugin archives (*.zip)"), "zip"));
		return fileChooser;
	}

	private void installFromZip()
	{
		JFileChooser fileChooser = zipChooser();
		if (fileChooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
		{
			return;
		}
		File zip = fileChooser.getSelectedFile();
		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip.toPath(),
			verifiedManager().trust(), verifiedManager().consent()))
		{
			installJudged(admission);
		}
		catch (InvalidPluginZipException invalid)
		{
			showInstallFailed(
				String.format(Messages.getString("settings.plugins.install.not.a.plugin.zip",
					"%s is not a plugin zip: %s"), invalid.getFileName(), invalid.getReason()));
		}
		catch (Exception exception)
		{
			showInstallFailed(failureReasonOf(exception));
		}
	}

	/**
	 * The manager that judges what is installed: without one nothing can be installed, since a zip
	 * that no check passed must not be loaded
	 */
	private VerifiedPluginManager verifiedManager()
	{
		if (pluginManager instanceof VerifiedPluginManager verified)
		{
			return verified;
		}
		throw new IllegalStateException(Messages.getString("settings.plugins.install.no.check",
			"this plugin manager cannot check a plugin zip"));
	}

	/**
	 * Installs the judged copy of the chosen zip: how it stands to the loaded plugins is decided
	 * first, a zip nobody signed and the user never accepted is installed only when the user
	 * accepts it now, and what is copied is the copy that was judged
	 */
	private void installJudged(final PluginZipAdmission admission) throws IOException
	{
		Path target = pluginManager.getPluginsRoots().getFirst().resolve(admission.fileName());
		PluginZipInstallation.Decision decision = PluginZipInstallation.decide(pluginManager,
			admission.judgedZip(), target);
		switch (decision.kind())
		{
			case REFUSED_OTHER_PLUGIN :
				throw new IOException(String.format(
					Messages.getString("settings.plugins.install.other.plugin",
						"%s holds the plugin %s, but the plugin installed under this name is %s"),
					admission.fileName(), decision.pluginId(), decision.otherPluginId()));
			case REFUSED_OTHER_FILE :
				throw new IOException(String.format(Messages.getString(
					"settings.plugins.install.other.name",
					"The plugin %s is loaded from another file, and %s holds no newer version of it"),
					decision.pluginId(), admission.fileName()));
			case REFUSED_SHIPPED :
				throw new IOException(String.format(
					Messages.getString("settings.plugins.install.shipped",
						"The plugin %s comes with the application and is updated with it"),
					decision.pluginId()));
			case REFUSED_API_VERSION :
				throw new IOException(String.format(Messages.getString(
					"settings.plugins.install.other.api",
					"The plugin %s is made for another version of the plugin API: it asks for %s, and this application brings %s"),
					decision.pluginId(), PluginArchives.requiredApiOf(admission.judgedZip()),
					PluginApiVersion.ofThisApplication()));
			default :
				break;
		}
		if (isTheInstalledVersion(admission, target, decision))
		{
			showAlreadyInstalled();
			return;
		}
		if (PluginZipInstallation.isDowngrade(pluginManager, decision, admission.judgedZip())
			&& !confirmDowngrade(decision.pluginId(),
				PluginArchives.pluginVersionOf(admission.judgedZip()),
				decision.loaded().getDescriptor().getVersion()))
		{
			return;
		}
		boolean userAccepts = !admission.passes();
		if (userAccepts && !confirmUnsigned(admission))
		{
			return;
		}
		if (decision.kind() == PluginZipInstallation.Kind.UPDATE_OF_LOADED)
		{
			installOverALoadedPlugin(admission, target, decision.loaded(), userAccepts);
		}
		else
		{
			installNewPlugin(admission, target, userAccepts);
		}
	}

	/** Whether the chosen zip holds what the loaded plugin was unpacked from already */
	private static boolean isTheInstalledVersion(final PluginZipAdmission admission,
		final Path target, final PluginZipInstallation.Decision decision) throws IOException
	{
		return decision.kind() == PluginZipInstallation.Kind.UPDATE_OF_LOADED && PluginArchives
			.isUnpackedFrom(admission.judgedZip(), PluginArchives.directoryOf(target));
	}

	private void showAlreadyInstalled()
	{
		JOptionPane.showMessageDialog(this,
			Messages.getString("settings.plugins.install.unchanged.message",
				"This version of the plugin is already installed. Nothing changed."),
			Messages.getString("settings.plugins.install.unchanged.title",
				"Plugin already installed"),
			JOptionPane.INFORMATION_MESSAGE);
	}

	/**
	 * Asks whether to install a zip no trusted key signed, with what the user needs to decide: the
	 * file name, the SHA-256 and the key that signed it or that there is no signature. The answer
	 * No is the default
	 *
	 * @param admission
	 *            the judged zip
	 * @return true only when the user answered Yes
	 */
	boolean confirmUnsigned(final PluginZipAdmission admission)
	{
		String signer = signerTextOf(admission);
		String message = String.format(Messages.getString(
			"settings.plugins.install.consent.message",
			"This plugin zip is not signed by a key this application trusts.%n%nFile: %s%nSHA-256: %s%nSigned by: %s%n%nA plugin runs with the same access as the application, including your vault. Install it only if you got it from a source you trust.%n%nInstall it?"),
			admission.fileName(), admission.sha256(), signer);
		Object yes = Messages.getString("settings.plugins.install.consent.yes", "Yes");
		Object no = Messages.getString("settings.plugins.install.consent.no", "No");
		return OwnedDialogs.ask(this, message,
			Messages.getString("settings.plugins.install.consent.title",
				"Install an unsigned plugin?"),
			JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, new Object[] { yes, no },
			no) == 0;
	}

	/**
	 * The "Signed by" line of the consent dialog: what the check found about the signature, so that
	 * a signature that exists and failed is not shown as no signature
	 */
	static String signerTextOf(final PluginZipAdmission admission)
	{
		return switch (admission.outcome())
		{
			case SIGNATURE_NOT_VALID -> String
				.format(Messages.getString("settings.plugins.install.consent.signature.not.valid",
					"a signature that does not verify: %s"), admission.reason());
			case CANNOT_BE_CHECKED -> String.format(
				Messages.getString("settings.plugins.install.consent.signature.cannot.be.checked",
					"a signature that could not be checked: %s"),
				admission.reason());
			default -> admission.signingKeyFingerprint().isEmpty()
				? Messages.getString("settings.plugins.install.consent.no.signature",
					"no signature")
				: String.format(
					Messages.getString("settings.plugins.install.consent.untrusted.key",
						"%s (a key this application does not trust)"),
					admission.signingKeyFingerprint());
		};
	}

	/**
	 * Asks whether to install an older version over the loaded plugin, naming both versions. A
	 * signature does not say which version is newer, so an older zip of the plugin, validly signed,
	 * can bring back a flaw a newer version fixed. The answer No is the default
	 *
	 * @param pluginId
	 *            the plugin the zip holds
	 * @param zipVersion
	 *            the version in the zip
	 * @param loadedVersion
	 *            the version that is installed
	 * @return true only when the user answered Yes
	 */
	boolean confirmDowngrade(final String pluginId, final String zipVersion,
		final String loadedVersion)
	{
		String message = String.format(Messages.getString(
			"settings.plugins.install.downgrade.message",
			"This zip holds version %2$s of the plugin %1$s, but version %3$s is installed.%n%nA signature does not say which version is newer, so an older signed zip can bring back a flaw that a newer version fixed. Install the older version only if you mean to.%n%nInstall version %2$s?"),
			pluginId, zipVersion, loadedVersion);
		Object yes = Messages.getString("settings.plugins.install.consent.yes", "Yes");
		Object no = Messages.getString("settings.plugins.install.consent.no", "No");
		return OwnedDialogs.ask(this, message,
			Messages.getString("settings.plugins.install.downgrade.title",
				"Install an older version?"),
			JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, new Object[] { yes, no },
			no) == 0;
	}

	/** What the install-failed dialog says: the message, or the kind of failure when it has none */
	static String failureReasonOf(final Exception exception)
	{
		String message = exception.getMessage();
		return message == null || message.isBlank()
			? exception.getClass().getSimpleName()
			: message;
	}

	private void showInstallFailed(final String reason)
	{
		OwnedDialogs.tell(this,
			String.format(Messages.getString("settings.plugins.install.failed.message",
				"Could not install the plugin: %s"), reason),
			Messages.getString("settings.plugins.install.failed.title", "Install failed"),
			JOptionPane.ERROR_MESSAGE);
	}

	/**
	 * Installs the zip of a plugin that is not loaded: put into the plugins directory with its
	 * signature, checked and unpacked as the start checks every zip, then loaded and started, or,
	 * where its directory is in use, left for the next start (#998). When the check refuses it, the
	 * zip goes out of the plugins directory again and an acceptance the user gave just now is taken
	 * back
	 */
	private void installNewPlugin(final PluginZipAdmission admission, final Path target,
		final boolean userAccepts) throws IOException
	{
		AtomicReference<PluginStartReport.ZipStatus> checked = new AtomicReference<>();
		admission.install(target, userAccepts, () -> {
			PluginStartReport.ZipStatus status = verifiedManager().admit(target);
			checked.set(status);
			if (!status.loaded() && !isLeftForTheNextStart(status, target))
			{
				throw new IOException(
					PluginTableModel.reasonText(status.reason()) + " (" + status.detail() + ")");
			}
		});
		if (checked.get().loaded())
		{
			loadAndStart(target);
			return;
		}
		reportUpdateForTheNextStart(Messages.getString(
			"settings.plugins.install.after.restart.message",
			"The plugin is in use. Its new version is installed and runs after the next start of the application."));
	}

	/**
	 * Whether the zip is verified and only its directory is in use, so the next start unpacks it
	 */
	private static boolean isLeftForTheNextStart(final PluginStartReport.ZipStatus status,
		final Path target)
	{
		return status.reason() == PluginStartReport.Reason.NOT_UNPACKED
			&& Files.isDirectory(PluginArchives.directoryOf(target));
	}

	/**
	 * Installs the zip of a plugin that is loaded: the zip and its signature alone are put into the
	 * plugins directory and the directory of the running plugin is left as it is, since its class
	 * loader reads loose classes from it and two versions would meet in it. The next start checks
	 * and unpacks the zip before any plugin is loaded (#1045)
	 */
	private void installOverALoadedPlugin(final PluginZipAdmission admission, final Path target,
		final PluginWrapper loaded, final boolean userAccepts) throws IOException
	{
		admission.install(target, userAccepts, () -> {
		});
		if (loaded.getPluginState() == PluginState.DISABLED)
		{
			reportUpdateForTheNextStart(Messages.getString(
				"settings.plugins.install.disabled.message",
				"The plugin is disabled and stays disabled. Its new version is installed and is used after the next start once you enable it."));
			return;
		}
		reportUpdateForTheNextStart(Messages.getString(
			"settings.plugins.install.after.restart.message",
			"The plugin is in use. Its new version is installed and runs after the next start of the application."));
	}

	private void loadAndStart(final Path target)
	{
		String pluginId = pluginManager.loadPlugin(target);
		if (pluginId != null)
		{
			pluginManager.startPlugin(pluginId);
		}
		refresh();
		onPluginsChanged.run();
	}

	private void reportUpdateForTheNextStart(final String message)
	{
		OwnedDialogs.tell(this, message,
			Messages.getString("settings.plugins.install.after.restart.title",
				"Plugin updated at the next start"),
			JOptionPane.INFORMATION_MESSAGE);
		refresh();
		onPluginsChanged.run();
	}

	private void openPluginsFolder()
	{
		try
		{
			File folder = pluginManager.getPluginsRoots().getFirst().toFile();
			if (Desktop.isDesktopSupported())
			{
				Desktop.getDesktop().open(folder);
			}
		}
		catch (Exception exception)
		{
			OwnedDialogs.tell(this,
				String.format(Messages.getString("settings.plugins.open.folder.failed.message",
					"Could not open the plugins folder: %s"), exception.getMessage()),
				Messages.getString("settings.plugins.open.folder.failed.title",
					"Open folder failed"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Re-reads the plugin list from the plugin manager into the table */
	public void refresh()
	{
		tableModel.setPlugins(pluginManager.getPlugins(), reportOf(pluginManager));
	}

	/**
	 * What the check at the start made of the plugins directory, for a manager that made one;
	 * another manager has no report, and its plugins show no trust
	 */
	private static PluginStartReport reportOf(final PluginManager pluginManager)
	{
		return pluginManager instanceof VerifiedPluginManager verified
			? verified.report()
			: PluginStartReport.NOT_CHECKED;
	}

	/**
	 * The table model over the plugin manager's plugins, followed by what the check at the start
	 * did not load: a zip that did not pass and a directory no verified zip stands beside, each
	 * with its reason (#1093)
	 */
	static final class PluginTableModel extends AbstractTableModel
	{
		private static final long serialVersionUID = 1L;
		private static final int TRUST_COLUMN = 3;

		private static String[] columns()
		{
			return new String[] { Messages.getString("settings.plugins.column.plugin", "Plugin"),
					Messages.getString("settings.plugins.column.version", "Version"),
					Messages.getString("settings.plugins.column.state", "State") };
		}

		private final transient String[] columnNames = columns();

		private transient List<PluginWrapper> plugins;
		private transient PluginStartReport report;

		PluginTableModel(List<PluginWrapper> plugins)
		{
			this(plugins, PluginStartReport.NOT_CHECKED);
		}

		PluginTableModel(List<PluginWrapper> plugins, PluginStartReport report)
		{
			this.plugins = plugins;
			this.report = report;
		}

		void setPlugins(List<PluginWrapper> plugins, PluginStartReport report)
		{
			this.plugins = plugins;
			this.report = report;
			fireTableDataChanged();
		}

		void setPlugins(List<PluginWrapper> plugins)
		{
			setPlugins(plugins, report);
		}

		/** The plugin of a row, null for a row that names what was not loaded */
		PluginWrapper getPluginAt(int row)
		{
			return row < plugins.size() ? plugins.get(row) : null;
		}

		@Override
		public int getRowCount()
		{
			return plugins.size() + report.notLoaded().size() + report.refusedDirectories().size();
		}

		@Override
		public int getColumnCount()
		{
			return columnNames.length + 1;
		}

		@Override
		public String getColumnName(int column)
		{
			return column == TRUST_COLUMN
				? Messages.getString("settings.plugins.column.trust", "Trust")
				: columnNames[column];
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex)
		{
			if (rowIndex < plugins.size())
			{
				return loadedPluginValue(plugins.get(rowIndex), columnIndex);
			}
			int notLoadedIndex = rowIndex - plugins.size();
			List<PluginStartReport.ZipStatus> notLoaded = report.notLoaded();
			if (notLoadedIndex < notLoaded.size())
			{
				return notLoadedZipValue(notLoaded.get(notLoadedIndex), columnIndex);
			}
			return refusedDirectoryValue(
				report.refusedDirectories().get(notLoadedIndex - notLoaded.size()), columnIndex);
		}

		private Object loadedPluginValue(PluginWrapper wrapper, int columnIndex)
		{
			PluginState state = wrapper.getPluginState();
			return switch (columnIndex)
			{
				case 0 -> wrapper.getPluginId();
				case 1 -> wrapper.getDescriptor().getVersion();
				case 2 -> state == null ? "" : state.toString();
				case TRUST_COLUMN -> trustOf(wrapper);
				default -> "";
			};
		}

		private String trustOf(PluginWrapper wrapper)
		{
			return report.statusOfDirectory(wrapper.getPluginPath())
				.map(status -> status.standing() == PluginStartReport.Standing.INSTALLED_BY_USER
					? Messages.getString("settings.plugins.trust.installed.by.user",
						"unsigned, installed by you")
					: Messages.getString("settings.plugins.trust.signed", "signed"))
				.orElse("");
		}

		private static Object notLoadedZipValue(PluginStartReport.ZipStatus status, int columnIndex)
		{
			String name = status.zip().getFileName().toString();
			return switch (columnIndex)
			{
				case 0 -> name;
				case 2 -> Messages.getString("settings.plugins.state.not.loaded", "not loaded");
				case TRUST_COLUMN -> reasonWithDetail(status);
				default -> "";
			};
		}

		private static Object refusedDirectoryValue(Path directory, int columnIndex)
		{
			return switch (columnIndex)
			{
				case 0 -> directory.getFileName().toString();
				case 2 -> Messages.getString("settings.plugins.state.not.loaded", "not loaded");
				case TRUST_COLUMN -> Messages.getString("settings.plugins.refused.directory",
					"folder without a verified zip");
				default -> "";
			};
		}

		/**
		 * The localized reason a zip is not loaded, with the detail of the check after it when
		 * there is one
		 */
		static String reasonWithDetail(PluginStartReport.ZipStatus status)
		{
			String reason = reasonText(status.reason());
			String detail = status.detail().strip();
			return detail.isEmpty() ? reason : reason + " (" + detail + ")";
		}

		/** The localized reason a zip is not loaded, found by the reason's name */
		static String reasonText(PluginStartReport.Reason reason)
		{
			return switch (reason)
			{
				case NO_SIGNATURE_FILE -> Messages.getString(
					"settings.plugins.refused.no.signature.file",
					"no signature file beside the zip");
				case SIGNATURE_NOT_VALID -> Messages.getString(
					"settings.plugins.refused.signature.not.valid",
					"the signature does not fit this zip or is by a key that is not trusted");
				case SIGNING_KEY_NOT_PINNED -> Messages.getString(
					"settings.plugins.refused.signing.key.not.pinned",
					"signed by a key that is not the plugin signing key");
				case CANNOT_BE_CHECKED -> Messages.getString(
					"settings.plugins.refused.cannot.be.checked",
					"could not be checked: no trusted key, or an unreadable signature");
				case UNREADABLE -> Messages.getString("settings.plugins.refused.unreadable",
					"could not be read");
				case NOT_UNPACKED -> Messages.getString("settings.plugins.refused.not.unpacked",
					"could not be unpacked");
				case UNSAFE_DIRECTORY -> Messages.getString(
					"settings.plugins.refused.unsafe.directory",
					"its folder is or holds a link, so it was changed after it was unpacked");
				case NAME_CLASH -> Messages.getString("settings.plugins.refused.name.clash",
					"its name collides with that of another plugin zip");
				case OTHER_VERSION_LOADED -> Messages.getString(
					"settings.plugins.other.version.loaded",
					"another version of this plugin is loaded");
				case SHIPPED_PLUGIN_LOADED -> Messages.getString(
					"settings.plugins.shipped.plugin.loaded",
					"the plugin of this name that comes with the application is loaded");
				case API_VERSION_DOES_NOT_FIT -> Messages.getString(
					"settings.plugins.refused.api.version",
					"made for another version of the plugin API");
				case NONE -> "";
			};
		}
	}
}
