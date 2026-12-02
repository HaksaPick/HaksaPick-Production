package com.haksapick.chat;

import com.haksapick.chat.ChatContract.SearchPlan;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ChatSearchValidationTest {
    @Test void eligibilityOnlyRefinementUsesRecentSources() {
        var recent=List.of("1","2");
        var plan=new SearchPlan("refine",List.of(),List.of(),null,null,null,true);
        assertDoesNotThrow(()->ChatSearchValidation.plan(plan,true,recent));
        assertEquals(recent,ChatSearchValidation.referenceIds(plan,recent));
    }

    @Test void eligibilityOnlyRefinementCannotExpandSourceScope() {
        var recent=List.of("1","2");
        for (var plan:List.of(
                new SearchPlan("refine",List.of(),List.of("99"),null,null,null,true),
                new SearchPlan("refine",List.of(),List.of(),null,null,null,false),
                new SearchPlan("search",List.of(),List.of(),null,null,null,true))) {
            assertThrows(ResponseStatusException.class,()->ChatSearchValidation.plan(plan,true,recent));
        }
        var plan=new SearchPlan("refine",List.of(),List.of(),null,null,null,true);
        assertThrows(ResponseStatusException.class,()->ChatSearchValidation.plan(plan,true,List.of()));
        assertThrows(ResponseStatusException.class,()->ChatSearchValidation.plan(plan,false,recent));
    }
}
