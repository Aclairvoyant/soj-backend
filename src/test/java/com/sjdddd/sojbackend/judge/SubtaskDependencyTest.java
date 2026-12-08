package com.sjdddd.sojbackend.judge;
import com.sjdddd.sojbackend.judge.strategy.*;
import com.sjdddd.sojbackend.judge.codesandbox.model.SubtaskResult;
import com.sjdddd.sojbackend.model.dto.question.SubtaskConfig;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SubtaskDependencyTest {
    private SubtaskConfig config(int id, Integer... dependencies) {
        var c=new SubtaskConfig();c.setSubtaskNumber(id);c.setDependencies(List.of(dependencies));c.setEnableDependency(true);return c;
    }
    private SubtaskResult result(int id, boolean passed) {
        var r=new SubtaskResult();r.setSubtaskNumber(id);r.setStatus(passed?"PASSED":"FAILED");r.setScore(passed?30:0);r.setScoreRate(passed?1.0:0.0);return r;
    }
    @Test void topologicalOrderAndTransitiveFailure() {
        var configs=List.of(config(3,2),config(2,1),config(1));
        var resolver=new SubtaskDependencyResolver();
        assertEquals(List.of(1,2,3),resolver.getTopologicalOrder(configs));
        var results=List.of(result(3,true),result(2,true),result(1,false));
        new SubtaskScoreCalculator().applySubtaskDependenciesWithResolver(configs,results);
        assertTrue(results.stream().allMatch(r->r.getScore()==0));
    }
    @Test void cycleRejected() {
        assertThrows(IllegalArgumentException.class,()->new SubtaskDependencyResolver().getTopologicalOrder(List.of(config(1,2),config(2,1))));
    }
}
