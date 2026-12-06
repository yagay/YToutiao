package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class RulesTest {
    @Test public void matchesOnlyKnown(){Rules.Config c=new Rules.Config(true,true,false,false,false,"foo","",false);assertTrue(c.matches(new Rules.Item(true,true,false,false,false,"","")));assertTrue(c.matches(new Rules.Item(true,false,false,false,false,"FOO","")));assertFalse(c.matches(new Rules.Item(false,true,true,true,true,"foo",""))); }
    @Test public void preservesUnknownAndInput(){List<Integer> original=List.of(1,2,3);assertEquals(List.of(1,3),Rules.filtered(original,x->x==2,false));assertEquals(List.of(1,2,3),original);}
    @Test public void protectsEmpty(){List<Integer> original=List.of(1,2);assertSame(original,Rules.filtered(original,x->true,false));assertTrue(Rules.filtered(original,x->true,true).isEmpty());}
    @Test public void blankKeywords(){assertFalse(Rules.contains("abc","  \n "));assertTrue(Rules.contains("ABC","abc"));}
}
