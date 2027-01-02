# Test plan: Screens, settings, keyboard and help - PRIO 4

- **PRIO**: 4
- **Suites**: TS-0009, TS-0011, TS-0012, TS-0014
- **Issues**: #63, #868, #885, #1097
- **Release smoke**: none

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0009 Multiple screens

- [ ] TC-0090 Start the application on the second screen: the sign-in dialog appears there,
      and the main window opens on the same screen. - automated by
      `TheSecondScreenUiTest#theApplication_opensOnTheScreenOfThePointer` (two screens side by
      side on X11, the pointer on the one and on the other)
- [ ] TC-0091 Open dialogs from the main window (settings, edit entry, save certificate):
      each appears on the screen the application is on. - automated by
      `TheSecondScreenUiTest#everyDialog_opensOnTheScreenOfTheMainWindow` (the main window on
      the second screen; the settings and the certificate with the pointer on the first)
- [ ] TC-0185 Sign in on the second screen: the main window opens maximized there, with its title
      bar, and View > Window > Maximize is greyed out. View > Window > Restore: the window has
      about 8/10 of the width and height of the screen, stays centred on the SECOND screen and its
      title bar is reachable. Maximize, then the restore button in the title bar: the window has
      the smaller size again. View > Window > Minimize: the window goes to the task bar or dock and
      comes back from there in the state it had. After a restart the window is maximized again,
      and Restore makes it smaller again. The same on the first screen, the one with the desktop's
      own bar (#1610: GNOME treats a screen with a bar differently from one without). - automated by
      `TheWindowMenuMaximizesMinimizesAndRestoresUiTest#maximizeRestoreAndMinimize_changeTheStateOfTheWindow`
      (the state after each item),
      `TheWindowMenuMaximizesMinimizesAndRestoresUiTest#theMainWindow_isMaximizedAfterTheStart` and
      `TheWindowMenuMaximizesMinimizesAndRestoresUiTest#restore_afterTheStartAndAfterMaximize_givesTheSmallerSize`
      (the size after Restore), on one screen, and by
      `TheSecondScreenUiTest#theWindowMenu_actsOnTheScreenOfTheMainWindow` (Maximize greyed out
      after the start, Restore, Maximize and Minimize, on each of two screens); that a start fills
      the screen of the pointer by
      `TheSecondScreenUiTest#theApplication_opensOnTheScreenOfThePointer`; coming back from the task
      bar or dock and whether the window manager's title-bar buttons agree with the menu manual
      only (the harness runs fluxbox)
- [ ] TC-0186 On a Wayland desktop (GNOME, `echo $XDG_SESSION_TYPE` prints `wayland`) with two
      screens: put the mouse pointer on the second screen, click there on the desktop or a
      window of another program, and start the application without moving the pointer. The
      sign-in dialog opens centred on the second screen; sign in, and the main window opens on
      the same screen. Repeat with the pointer on the first screen. - automated half:
      `ScreenPlacementOwnerTest#onWayland_theDesktopPlacesTheDialog_whenTheOwnerIsNotShowing`
      (with `WAYLAND_DISPLAY` set, a dialog whose owner is not showing yet is left to the
      desktop) and `ScreenPlacementOwnerTest#onX11_theApplicationPlacesTheDialog_whenTheOwnerIsNotShowing`;
      where the desktop puts it: manual only (the harness runs Xvfb under fluxbox, no Wayland
      compositor)
- [ ] TC-0198 With two screens, View > Window > Move to Screen lists them from left to right with
      their sizes, and the one the main window is on is greyed out. Choose the other one: the
      maximized window is maximized there, and View > Window > Restore makes it smaller on that
      screen. Make it a size of your own and move it back: it keeps the size. With one screen,
      Move to Screen itself is greyed out. - automated by
      `TheSecondScreenUiTest#moveToScreen_keepsTheMainWindowMaximized`,
      `TheSecondScreenUiTest#moveToScreen_keepsTheSizeOfTheMainWindow` (both ways, on X11 under
      fluxbox) and `WindowStateMenuTest#moveToScreen_isGreyedOut_whenThereIsOneScreen`; under
      GNOME on Wayland manual only
- [ ] TC-0188 On a screen of 1366x768, open each tool of the Plugins menu: its window lies
      within the application's window, and what does not fit is reached by a scroll bar. The tab
      key moves to a control below the edge: the window scrolls to it. - automated by
      `ToolWindowsOnASmallScreenUiTest#everythingIsWithinReach_whenTheScreenIsSmall`,
      `ToolWindowsOnASmallScreenInGermanUiTest#everythingIsWithinReach_whenTheScreenIsSmall`
      (every shipped plugin, the main window as large as on that screen) and
      `ToolWindowsOnASmallScreenUiTest#theTabKey_scrolls_whenTheControlItReachesIsBelowTheEdge`.
      The certificate wizards open in windows of their own, not within the application's; their
      size is capped to the screen by `WizardWindowSizeTest#theWindowStaysOnTheScreen` (the
      calculation), and how they look on a screen that small is manual only

## TS-0011 Settings

- [ ] TC-0110 Switch the view to desktop, close the dialog: the application stands in that
      view at once. - automated by
      `ViewModeSwitchUiTest#theViewChosenInTheSettingsIsTheViewTheFrameIsIn`
- [ ] TC-0111 Restart: it opens in the same view. - automated by
      `ViewModeSwitchUiTest#theChosenViewIsTheViewTheApplicationOpensInNextTime` (the file
      holds the view and the restart is `AbstractUiTest#shutdownApplication` plus a new
      sign-in, in the same JVM) and
      `ReleaseSmokeTest#aViewAndALookChosenInTheSettingsAreThoseOfTheNextStart`
      (the installed release, ended and started again as a process: the desktop view, then the
      panel view)
- [ ] TC-0112 Change the look, restart: the look is still there. - automated by
      `LookAndFeelSurvivesRestartUiTest#theLookChosenInTheSettingsIsStillActiveAfterARestart`
      (chosen in the settings dialog, restart in the same JVM) and
      `SignInDialogLookAndFeelUiTest#thePersistedLookAndFeelIsAlreadyActiveOnTheSignInDialog`
      (a persisted look is active at sign-in) and
      `ReleaseSmokeTest#aViewAndALookChosenInTheSettingsAreThoseOfTheNextStart`
      (the installed release, ended and started again as a process: a dark look, then the light
      one, read off the sign-in dialog and off the main window)
- [ ] TC-0189 Choose `Deutsch` as the language in the General tab, close the dialog: the
      running application stays in its language; after a restart the sign-in dialog, the menu
      and the plugins' windows speak German. Choose `System language` again and restart: the
      language is that of the desktop. - automated in part by
      `TheChosenLanguageUiTest#theLanguageChosenInTheSettings_isSpokenFromTheNextStartOn`
      (the start is a JVM of its own, read off the sign-in dialog) and
      `TheChosenLanguageUiTest#aStart_speaksWhatTheSettingsFileSays` (English and German
      desktops, and the settings files of earlier versions)

## TS-0012 Keyboard

- [ ] TC-0120 Sign-in dialog: the caret is in the master password field at once, Enter
      signs in. - automated by
      `SigninFocusUiTest#afterAPasswordSignInTheDialogOpensOnTheField` (the dialog's initial
      component is the field once the password is switched on, as it is after an earlier
      password sign-in) and `SigninFocusUiTest#theDialogOpensOnTheMasterPassword` (a fresh
      profile: the box first, then the field), and
      `SignInEnterSubmitUiTest#pressingEnterInTheMasterPasswordFieldSignsIn` (Enter is sent
      as the field's action event, `SignInDialogSteps#enterInMasterPasswordAndAwaitSignIn`) and
      `ReleaseSmokeTest#aViewAndALookChosenInTheSettingsAreThoseOfTheNextStart`
      (the installed release: nothing gives the field the focus, the password and Enter come
      from the keyboard of the X display)
- [ ] TC-0121 In the tree: Del deletes, F2 renames, Ins creates - each with its confirmation
      where there is one. - automated by
      `TheKeyboardWorksTheTreeAndTheSearchUiTest#theKeysOfTheTree_workOnTheNodeAClickSelected`
      (the keys pressed on the display after a click on the node: F2 and a new name, Ins and the
      name of the child, Del and Enter in the question);
      `TreeShortcutsUiTest#f2OpensTheSelectedNodeForEditing`,
      `TreeShortcutsUiTest#deleteAsksBeforeItRemovesTheSelectedNode` (closing the question keeps
      the node) and `DeleteNodeCancelUiTest#cancellingNodeDeletionKeepsTheNode` (Cancel)
- [ ] TC-0122 Search field in the toolbar: typing jumps to the first match, Enter to the
      next. - automated by
      `TheKeyboardWorksTheTreeAndTheSearchUiTest#typingInTheSearchField_jumpsToTheFirstMatch_andEnterToTheNext`
      (a click into the field, the keys pressed on the display) and
      `ToolbarSearchUiTest#typingJumpsToTheFirstMatchAndEnterToTheNext` (and around again)
- [ ] TC-0123 After a sign-in, "add node..." from the tree's context menu: the "New node" dialog has
      the keyboard at once, and what is typed without a click lands in its name field; Enter adds
      the node. Once after the sign-in at the start, once after a sign-in through "File > Open
      Database..." while the main window shows. - automated by
      `TheKeyboardWorksTheTreeAndTheSearchUiTest#theNewNodeDialog_hasTheKeyboardAtOnce_afterTheSignInAtTheStart`
      and
      `TheKeyboardWorksTheTreeAndTheSearchUiTest#theNewNodeDialog_hasTheKeyboardAtOnce_afterASignInFromTheMainWindow`.
      The window manager of the test display, fluxbox, needs the current time told before the dialog
      opens, or it leaves the keyboard with the main window (measured 2026-12-26, 10 of 12 times);
      other window managers manual only

## TS-0014 Help buttons and the wiki

- [ ] TC-0140 Every Help button in the sign-in dialogs opens a wiki page that exists, not a
      "page does not exist" editor (#868). - automated in part: that each of the two Help
      buttons opens the page the plan names and that the page is in `docs/wiki/` by
      `SignInHelpButtonsUiTest#signInHelpButton_opensTheOpenExistingPage_whenClicked` and
      `SignInHelpButtonsUiTest#createHelpButton_opensTheCreateNewPage_whenClicked` (the real button
      is clicked, the link is recorded, no browser opens); that every page the application and its
      documents link, the released versions' help links included, is in `docs/wiki/` by
      `WikiLinksTest#everyLinkedPage_isInTheWikiSource` and
      `WikiLinksTest#everyPageAReleasedVersionLinks_isInTheWikiSource`; that the Wiki button of
      Help > Info carries the wiki address by
      `ApplicationInfoPanelTest#theWikiButtonCarriesTheWikiAddressOfTheInfo_andTheDefaultOneIsTheWikiHome` and
      `ApplicationInfoPanelTest#theWikiButtonCarriesTheAddressTheInfoGives_notAFixedOne`.
      Manual only: that the published wiki, the mirror of `docs/wiki/`, serves the page (it needs
      the network and the workflow's run), and that the browser opens it
