package com.sjdddd.sojbackend.distributed;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedJudgeNodeServiceImpl;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NodeLanguageContractTest {
    @Test void languageUsesJsonMembershipAndBoundCanonicalParameter() {
        var service=spy(new DistributedJudgeNodeServiceImpl());
        doReturn(List.of()).when(service).list(any(Wrapper.class));
        service.getOnlineNodesByLanguage("c");
        var capture=org.mockito.ArgumentCaptor.forClass(QueryWrapper.class);
        verify(service).list(capture.capture());
        var wrapper=capture.getValue();
        String sql=wrapper.getSqlSegment();
        assertTrue(sql.contains("JSON_CONTAINS(supportedLanguages, JSON_QUOTE("));
        assertFalse(sql.contains("LIKE"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("c"));
        assertFalse(wrapper.getParamNameValuePairs().containsValue("%c%"));
        assertEquals("cpp",DistributedJudgeNodeServiceImpl.normalizeLanguage("C++"));
        assertEquals("python",DistributedJudgeNodeServiceImpl.normalizeLanguage(" python3 "));
        assertEquals("go",DistributedJudgeNodeServiceImpl.normalizeLanguage("golang"));
    }
}
