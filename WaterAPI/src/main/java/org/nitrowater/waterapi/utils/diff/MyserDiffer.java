package org.nitrowater.waterapi.utils.diff;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A utility class for computing the differences between two lists using the Myers diff algorithm (dynamic programing).
 * @param <T> Type of elements in the lists to be compared, must be comparable.
 */
public class MyserDiffer<T extends Comparable<T>> {
    private MyserDiffer() {}

    public static <T extends Comparable<T>> List<Diff<T>> diff(List<T> base, List<T> target) {
        SearchResult result = search(base, target);
        return backtrack(base, target, result);
    }

    private static <T> SearchResult search(List<T> base, List<T> target){
        int n = base.size();
        int m = target.size();
        int maxDistance = m + n;

        List<int[]> vHistory = new ArrayList<>(); // v array history for backtrace
        int[] v = new int[2 * maxDistance + 1]; // diagonal max x
        Arrays.fill(v, -1);

        v[maxDistance + 1] = 0;
        for(int d = 0; d <= maxDistance; d++) {
            vHistory.add(v.clone());
            for(int k = -d; k <= d; k+=2) {
                int x, y;
                // Transfer equation
                // v[d, k] = max(v[d - 1, k - 1] + 1, v[d - 1, k + 1] + free for equal value diagonal)

                // when k == -d, only came from k - 1 going down
                if(k == -d || (k != d && v[maxDistance + k + 1] >  v[maxDistance + k - 1] )) {
                    x = v[maxDistance + k + 1]; // from k + 1
                } else {
                    x = v[maxDistance + k - 1] + 1;
                }

                y = x - k;
                while(x < n && y < m && base.get(x).equals(target.get(y))) {
                    x++;
                    y++;
                }
                // update v
                v[maxDistance + k] = x;

                if(x >= n && y >= m){
                    vHistory.add(v.clone());
                    return new SearchResult(vHistory, d, maxDistance);
                }
            }
        }
        throw new IllegalStateException("Diff search failed to reach target"); // suppose not be here
    }

    private static <T extends Comparable<T>> List<Diff<T>> backtrack(List<T> base, List<T> target, SearchResult searchRes) {
        // destination
        int x = base.size();
        int y = target.size();

        List<Diff<T>> res = new ArrayList<>();

        int md = searchRes.maxDistance;
        for(int d = searchRes.finalDistance; d > 0; d--){
            // vHistory[d] holds V_{d-1}: the state BEFORE iteration d,
            // i.e. the trace entry used to determine the move into step d.
            int[] prevV = searchRes.vHistory.get(d);

            int k = x - y;
            int prevK;

            boolean isDown = k == -d || (k != d && prevV[k + 1 + md] > prevV[k - 1 + md]);
            if(isDown) {
                prevK = k + 1;
            } else {
                prevK = k - 1;
            }

            int prevX = prevV[prevK + md];
            int prevY = prevX - prevK;

            // Walk back the diagonal (snake) of equal elements.
            while(x > prevX && y > prevY){
                x--;
                y--;
                res.add(new Diff<>(DiffType.EQUAL, base.get(x)));
            }

            if(x == prevX) {
                // moved down => an element was inserted from target
                res.add(new Diff<>(DiffType.ADDED, target.get(y - 1)));
            } else {
                // moved right => an element was deleted from base
                res.add(new Diff<>(DiffType.REMOVED, base.get(x - 1)));
            }
            x = prevX;
            y = prevY;
        }
        // backtrack to the beginning (leading equal elements)
        while (x > 0 && y > 0 && base.get(x - 1).equals(target.get(y - 1))) {
            x--; y--;
            res.add(new Diff<>(DiffType.EQUAL, base.get(x)));
        }
        // reverse the result
        Collections.reverse(res);
        return res;
    }

    private record SearchResult(List<int[]> vHistory, int finalDistance, int maxDistance){}
}
