package rogueknight.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import rogueknight.board.Position;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GenericEnemyPolicyRankingTest {

    private static Position at(String notation) {
        return Position.fromNotation(notation);
    }

    private static GenericEnemyPolicy.Candidate candidate(String square, boolean moveAttack,
            boolean safe, boolean threat, int distance) {
        return new GenericEnemyPolicy.Candidate(at(square), moveAttack, safe, threat, distance);
    }

    @Test
    void rankingOrderMatchesDec02() {
        GenericEnemyPolicy.Candidate moveAttack = candidate("h8", true, false, false, 7);
        GenericEnemyPolicy.Candidate safeThreatC2 = candidate("c2", false, true, true, 2);
        GenericEnemyPolicy.Candidate safeThreatC5 = candidate("c5", false, true, true, 2);
        GenericEnemyPolicy.Candidate safeThreatFar = candidate("a1", false, true, true, 6);
        GenericEnemyPolicy.Candidate safeOnlyNear = candidate("a2", false, true, false, 1);
        GenericEnemyPolicy.Candidate unsafeThreatNear = candidate("a3", false, false, true, 1);
        List<GenericEnemyPolicy.Candidate> shuffled = new ArrayList<>(List.of(
            unsafeThreatNear, safeOnlyNear, safeThreatFar, safeThreatC5, moveAttack, safeThreatC2
        ));
        Collections.reverse(shuffled);

        shuffled.sort(GenericEnemyPolicy.RANKING);

        assertEquals(
            List.of(moveAttack, safeThreatC2, safeThreatC5, safeThreatFar, safeOnlyNear, unsafeThreatNear),
            shuffled
        );
    }
}
