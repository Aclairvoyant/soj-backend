package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.entity.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminWorkplaceContractsTest {
    @Test void catalogRequiresAdminAndConfirmsWrites() throws Exception {
        var actions = mock(PermissionActionMapper.class);
        var modules = mock(PermissionModuleMapper.class);
        var grants = mock(PermissionRoleActionMapper.class);
        var controller = new PermissionActionController(actions,modules,grants);
        for (var m : PermissionActionController.class.getDeclaredMethods()) {
            if (Set.of("create","edit","delete").contains(m.getName())) assertEquals("admin",m.getAnnotation(AuthCheck.class).mustRole());
        }
        var module = new PermissionModule(); module.setId(2L); module.setModuleCode("question");
        when(modules.selectOne(any())).thenReturn(module);
        var form = new PermissionActionController.ActionForm("question","review","Review","description");
        assertThrows(BusinessException.class, () -> controller.create(form));
        when(actions.insert(any(PermissionAction.class))).thenAnswer(inv -> { PermissionAction a=inv.getArgument(0); a.setId(9L); return 1; });
        assertEquals(9L,controller.create(form).getData());
        var action = new PermissionAction(); action.setId(9L); action.setModuleId(2L); action.setActionCode("review");
        when(actions.selectOne(any())).thenReturn(action);
        when(modules.selectById(2L)).thenReturn(module);
        when(actions.updateById(any(PermissionAction.class))).thenReturn(1);
        assertTrue(controller.edit(9L,form).getData());
        when(grants.selectCount(any())).thenReturn(1L);
        assertThrows(BusinessException.class, () -> controller.delete(9L));
        verify(actions,never()).deleteById(9L);
        when(grants.selectCount(any())).thenReturn(0L);
        when(actions.deleteById(9L)).thenReturn(1);
        assertTrue(controller.delete(9L).getData());
    }

    @Test void realQueriesRankEntirePopulationBeforeSearchAndReturnFilteredTotal() {
        var jdbc = new NamedParameterJdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:board;MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
        var sql = jdbc.getJdbcTemplate();
        sql.execute("CREATE TABLE `user`(id BIGINT,userName VARCHAR(32),isDelete INT)");
        sql.execute("CREATE TABLE user_rating(userId BIGINT,currentRating INT,isDelete INT)");
        sql.execute("CREATE TABLE user_rating_history(id BIGINT,userId BIGINT,ratingChange INT,createTime TIMESTAMP,isDelete INT)");
        sql.update("INSERT INTO `user` VALUES (1,'Alpha',0),(2,'Beta',0),(3,'Past',0)");
        sql.update("INSERT INTO user_rating VALUES (1,1900,0),(2,1500,0),(3,1000,0)");
        sql.update("INSERT INTO user_rating_history VALUES (1,1,-5,?,0),(2,2,20,?,0),(3,3,1000,?,0),(4,1,500,?,1)",
             LocalDate.now(), LocalDate.now(), LocalDate.now().minusMonths(2), LocalDate.now());
        var api = new RatingLeaderboardController(jdbc);
        var all = api.page("all","",2,1).getData();
        assertEquals(3L,all.get("total"));
        assertEquals("Beta", ((Map<?,?>)((List<?>)all.get("records")).get(0)).get("userName"));
        for (String period : List.of("week","month")) {
            assertEquals(2L,api.page(period,"",1,5).getData().get("total"));
            var found = api.page(period,"Alpha",1,5).getData();
            assertEquals(1L,found.get("total"));
            Map<?,?> entry = (Map<?,?>)((List<?>)found.get("records")).get(0);
            assertEquals(2L,entry.get("position"));
            assertEquals(-5,entry.get("change"));
        }
        assertThrows(BusinessException.class, () -> api.page("unknown","",1,20));
    }
}
