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
package io.github.astrapi69.mystic.crypt.ui.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginCommandContribution;
import picocli.CommandLine;

/**
 * Headless tests of {@link MysticCryptUiCli}: the command line is built from the library's own root
 * command plus whatever the plugins contribute, and a broken contribution must never take the whole
 * command line down.
 */
class MysticCryptUiCliTest
{

	/** A contribution like a plugin provides one */
	static class WorkingContribution implements PluginCommandContribution
	{
		@Override
		public List<Object> getCommands()
		{
			return List.of(new TestCommand());
		}
	}

	/** A contribution that fails the way a plugin with a missing class would */
	static class BrokenContribution implements PluginCommandContribution
	{
		@Override
		public List<Object> getCommands()
		{
			throw new IllegalStateException("this plugin is broken");
		}
	}

	@CommandLine.Command(name = "test-command", description = "a contributed command")
	static class TestCommand implements Runnable
	{
		@Override
		public void run()
		{
			System.out.print("");
		}
	}

	@ParameterizedTest
	@CsvSource({ "--cli,true", "-cli,false", "cli,false", "'',false" })
	void recognizesTheCliInvocationOnlyByTheExactSwitch(String argument, boolean expected)
	{
		assertEquals(expected, MysticCryptUiCli.isCliInvocation(new String[] { argument }));
	}

	@Test
	void withoutArgumentsTheApplicationStartsItsUserInterface()
	{
		assertFalse(MysticCryptUiCli.isCliInvocation(new String[0]),
			"an application started without arguments must show its window");
		assertFalse(MysticCryptUiCli.isCliInvocation(null));
	}

	@Test
	void stripsTheCliSwitchAndKeepsTheCommand()
	{
		String[] remaining = MysticCryptUiCli
			.stripCliArgument(new String[] { "--cli", "hash", "--text", "secret" });

		assertEquals(List.of("hash", "--text", "secret"), List.of(remaining));
	}

	@Test
	void theLibraryCommandsAreAvailableWithoutAnyContribution()
	{
		CommandLine commandLine = MysticCryptUiCli.newCommandLine(List.of());

		assertNotNull(commandLine.getCommandSpec().userObject(),
			"picocli must be able to instantiate the library's root command");
		assertFalse(commandLine.getSubcommands().isEmpty(),
			"the library's own subcommands must be reachable, was: "
				+ commandLine.getSubcommands().keySet());
	}

	/** The commands the library brings today; they must not need a contribution */
	@ParameterizedTest
	@ValueSource(strings = { "hash", "verify", "keygen", "checksum", "obfuscate", "encrypt",
			"decrypt", "share", "keyx", "convert" })
	void aLibraryCommandIsReachableThroughTheApplicationsCommandLine(String command)
	{
		assertTrue(MysticCryptUiCli.newCommandLine(List.of()).getSubcommands().containsKey(command),
			"'" + command + "' must be reachable without a plugin");
	}

	@Test
	void aContributedCommandIsAddedToTheLibraryCommands()
	{
		CommandLine commandLine = MysticCryptUiCli
			.newCommandLine(List.of(new WorkingContribution()));

		assertTrue(commandLine.getSubcommands().containsKey("test-command"),
			"the contributed command must be reachable, was: "
				+ commandLine.getSubcommands().keySet());
		assertTrue(commandLine.getSubcommands().containsKey("hash"),
			"a contribution must not replace the library commands");
	}

	@Test
	void aBrokenContributionIsSkippedInsteadOfBreakingTheCommandLine()
	{
		List<Object> commands = MysticCryptUiCli
			.commands(List.of(new BrokenContribution(), new WorkingContribution()));

		assertEquals(1, commands.size(),
			"the working contribution must survive a broken one next to it");
	}

	@Test
	@DisplayName("a plugin whose commands need a class that is gone is left out, and the others are there")
	void commands_leavesOutAPluginThatMissesAClass()
	{
		PluginCommandContribution unfit = () -> {
			throw new NoClassDefFoundError("a/class/the/host/no/longer/has");
		};

		assertEquals(1, MysticCryptUiCli.commands(List.of(unfit, new WorkingContribution())).size(),
			"the working contribution must survive the one that does not fit");
	}

	@Test
	void noContributionsAtAllIsNotAnError()
	{
		assertTrue(MysticCryptUiCli.commands(null).isEmpty());
		assertTrue(MysticCryptUiCli.commands(List.of()).isEmpty());
	}

	@Test
	void aLibraryCommandRunsThroughTheApplicationsCommandLine()
	{
		StringWriter out = new StringWriter();
		CommandLine commandLine = MysticCryptUiCli.newCommandLine(List.of());
		commandLine.setOut(new PrintWriter(out));

		int exitCode = commandLine.execute("checksum", "--help");

		assertEquals(0, exitCode, "the library command must run, wrote: " + out);
		assertFalse(out.toString().isBlank(), "the library command must produce output");
	}

	@Test
	void runsACommandEndToEndWithoutAnyPluginInstalled(
		@org.junit.jupiter.api.io.TempDir File emptyPluginsDirectory)
	{
		String original = System.getProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
		try
		{
			System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY,
				emptyPluginsDirectory.getAbsolutePath());

			// the whole path: load the plugins, build the command line, run, stop the plugins - the
			// exit code must be the one of the command, whatever happens while stopping
			assertEquals(0, MysticCryptUiCli.execute("checksum", "--help"));
			assertEquals(2, MysticCryptUiCli.execute("does-not-exist"),
				"an unknown command must end with picocli's usage exit code");
		}
		finally
		{
			if (original != null)
			{
				System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY, original);
			}
			else
			{
				System.clearProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
			}
		}
	}

	/**
	 * A command whose name the library already uses. Since 12.0.0 the library carries encrypt,
	 * decrypt, share, keyx and convert, and a plugin - one installed from anywhere - can name its
	 * own command like any of them.
	 */
	@CommandLine.Command(name = "hash", description = "a plugin command that wants a taken name")
	static class ClashingCommand implements Runnable
	{
		@Override
		public void run()
		{
		}
	}

	/**
	 * A clash used to cost everything: picocli refuses a duplicate name by throwing, and the throw
	 * happened while the command line was still being assembled, so one plugin command left the
	 * user with no command line at all. It is what a dependency bump did to this application when
	 * the library took the name 'keyx'.
	 */
	@Test
	void aClashingPluginCommandDoesNotTakeTheRestWithIt()
	{
		CommandLine commandLine = MysticCryptUiCli.newCommandLine(List.of(
			(PluginCommandContribution)() -> List.of(new ClashingCommand(), new TestCommand())));

		assertNotNull(commandLine);
		assertTrue(commandLine.getSubcommands().containsKey("test-command"),
			"the plugin command with a free name was lost");
		assertTrue(commandLine.getSubcommands().containsKey("keygen"),
			"the library commands were lost");
	}

	/**
	 * And the library keeps the name, because the other way it can go wrong is quieter and worse:
	 * where picocli does not throw it replaces, so 'hash' would silently become something else
	 */
	@Test
	void theLibraryKeepsAContestedName()
	{
		CommandLine commandLine = MysticCryptUiCli.newCommandLine(
			List.of((PluginCommandContribution)() -> List.of(new ClashingCommand())));

		assertFalse(
			commandLine.getSubcommands().get("hash").getCommandSpec()
				.userObject() instanceof ClashingCommand,
			"a plugin took over a name the library documents");
	}

	/**
	 * The plugins of this repository stopped contributing commands when 12.0.0 brought them into
	 * the library; the command line is a backlink to it, not a second implementation
	 */
	@Test
	void noPluginOfThisRepositoryContributesACommand()
	{
		assertTrue(MysticCryptUiCli.commands(List.of()).isEmpty());
	}

	@Test
	void theVerboseSwitchMapsOntoTheBackendsDefaultLevel()
	{
		String levelBefore = System
			.getProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY);
		try
		{
			System.clearProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY);
			MysticCryptUiCli.configureCliLogging();
			assertEquals("warn",
				System.getProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY),
				"without the switch only warnings and errors come");

			System.clearProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY);
			System.setProperty(MysticCryptUiCli.VERBOSE_PROPERTY, "true");
			MysticCryptUiCli.configureCliLogging();
			assertEquals("debug",
				System.getProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY),
				"the switch turns the debug lines on");

			// a level the caller set on the command line wins
			System.setProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY, "trace");
			MysticCryptUiCli.configureCliLogging();
			assertEquals("trace",
				System.getProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY),
				"whoever starts the JVM with the backends own property has decided");
		}
		finally
		{
			System.clearProperty(MysticCryptUiCli.VERBOSE_PROPERTY);
			if (levelBefore == null)
			{
				System.clearProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY);
			}
			else
			{
				System.setProperty(MysticCryptUiCli.SIMPLE_LOGGER_DEFAULT_LEVEL_PROPERTY,
					levelBefore);
			}
		}
	}

	@Test
	void thePluginsDirectoryCanBePointedSomewhereElse()
	{
		String original = System.getProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
		try
		{
			System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY, "/tmp/some-plugins");
			assertEquals(Path.of("/tmp/some-plugins"), MysticCryptUiCli.pluginsDirectory());

			System.clearProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
			assertTrue(
				MysticCryptUiCli.pluginsDirectory()
					.endsWith(Path.of(".config", "mystic-crypt-ui", "plugins")),
				"without the property the installed plugins directory is used, was: "
					+ MysticCryptUiCli.pluginsDirectory());
		}
		finally
		{
			if (original != null)
			{
				System.setProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY, original);
			}
			else
			{
				System.clearProperty(MysticCryptUiCli.PLUGINS_DIRECTORY_PROPERTY);
			}
		}
	}
}
