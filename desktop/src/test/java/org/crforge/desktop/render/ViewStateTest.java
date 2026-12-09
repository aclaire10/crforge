/*
 * crforge - https://github.com/voonhous/crforge
 * SPDX-License-Identifier: Apache-2.0
 * Porting this code? Please cite this file and the commit you read: see the README.
 */

package org.crforge.desktop.render;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A screen's view settings: the replay viewer opens in the game's view of side 1 and F flips it to
 * side 0's and back, the Ladder screen draws side 0's view and F leaves it, and T hides and shows
 * the annotations on both.
 */
class ViewStateTest {

  @Test
  @DisplayName("a replay opens in side 1's view, and F flips it to side 0's view and back")
  void aReplayOpensInSideOnesView() {
    ViewState view = ViewState.replay();

    assertThat(view.isFlippable()).isTrue();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_1);
    assertThat(view.getOrientation().bottomSide()).isEqualTo(1);
    assertThat(view.statusLines())
        .containsExactly("view: side 1 at bottom (F flips)", ViewState.ANNOTATIONS_NOTE);

    assertThat(view.flip()).isTrue();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_0);
    assertThat(view.statusLines()).first().isEqualTo("view: side 0 at bottom (F flips)");

    assertThat(view.flip()).isTrue();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_1);
  }

  @Test
  @DisplayName("the Ladder screen draws side 0's view, and F does not flip it")
  void theLadderScreenDrawsSideZerosView() {
    ViewState view = ViewState.ladder();

    assertThat(view.isFlippable()).isFalse();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_0);

    assertThat(view.flip()).isFalse();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_0);
    // No orientation line where F does nothing; the annotations note stays.
    assertThat(view.statusLines()).containsExactly(ViewState.ANNOTATIONS_NOTE);
  }

  @Test
  @DisplayName("the annotations are shown at first on both screens, and T hides and shows them")
  void annotationsToggle() {
    for (ViewState view : new ViewState[] {ViewState.replay(), ViewState.ladder()}) {
      assertThat(view.isAnnotations()).isTrue();
      view.toggleAnnotations();
      assertThat(view.isAnnotations()).isFalse();
      view.toggleAnnotations();
      assertThat(view.isAnnotations()).isTrue();
    }
  }

  @Test
  @DisplayName("hiding the annotations leaves the orientation, and flipping leaves the annotations")
  void theTwoSettingsAreIndependent() {
    ViewState view = ViewState.replay();

    view.toggleAnnotations();
    assertThat(view.getOrientation()).isEqualTo(ViewOrientation.SIDE_1);
    view.flip();
    assertThat(view.isAnnotations()).isFalse();
  }

  @Test
  @DisplayName("a side is named by its colour, with its player's name when a replay gives one")
  void aSideIsNamedByColourAndPlayer() {
    ViewState view = ViewState.replay();
    assertThat(view.sideLabel(0)).isEqualTo("red");
    assertThat(view.sideLabel(1)).isEqualTo("blue");

    view.setPlayers(List.of("MODEL", "SCRIPTED BOT"));
    assertThat(view.sideLabel(0)).isEqualTo("red (MODEL)");
    assertThat(view.sideLabel(1)).isEqualTo("blue (SCRIPTED BOT)");

    // F swaps the colours; each player's name stays with its side.
    view.flip();
    assertThat(view.sideLabel(0)).isEqualTo("blue (MODEL)");
    assertThat(view.sideLabel(1)).isEqualTo("red (SCRIPTED BOT)");

    // A side without a name, a blank name, or no names at all: the colour alone.
    view.setPlayers(Arrays.asList(null, " "));
    assertThat(view.sideLabel(0)).isEqualTo("blue");
    assertThat(view.sideLabel(1)).isEqualTo("red");
    view.setPlayers(null);
    assertThat(view.sideLabel(0)).isEqualTo("blue");
  }
}
