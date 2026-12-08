package com.sjdddd.sojbackend.service;

import com.aliyun.oss.OSS;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.config.OssConfig;
import com.sjdddd.sojbackend.controller.AnnouncementController;
import com.sjdddd.sojbackend.controller.PermissionManagementController;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.PermissionOperationLogMapper;
import com.sjdddd.sojbackend.model.dto.announcement.AnnouncementQueryRequest;
import com.sjdddd.sojbackend.model.dto.permission.PermissionOperationLogQueryRequest;
import com.sjdddd.sojbackend.model.entity.Announcement;
import com.sjdddd.sojbackend.model.entity.PermissionOperationLog;
import com.sjdddd.sojbackend.model.entity.UserCheckin;
import com.sjdddd.sojbackend.service.impl.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommunityAndExportRegressionTest {
    @Test void hiddenAnnouncementIsAbsentFromDetailAndSearchIsGrouped() {
        var announcements = mock(AnnouncementService.class);
        var item = new Announcement(); item.setStatus(1);
        when(announcements.getById(1L)).thenReturn(item);
        var controller = new AnnouncementController();
        ReflectionTestUtils.setField(controller, "announcementService", announcements);
        assertThrows(BusinessException.class, () -> controller.getAnnouncementVOById(1L, null));
        var request = new AnnouncementQueryRequest(); request.setSearchText("赛");
        var wrapper = new AnnouncementServiceImpl().getQueryWrapper(request);
        assertTrue(wrapper.getSqlSegment().contains("AND (title LIKE"), wrapper::getSqlSegment);
        assertTrue(wrapper.getSqlSegment().contains("status ="));
    }

    @Test void duplicateCheckinIsAnOrdinaryAlreadyCheckedInResult() {
        var service = new UserCheckinServiceImpl() {
            int writes;
            @Override public boolean save(UserCheckin row) {
                assertEquals(7L, row.getUserId());
                if (++writes == 2) throw new DuplicateKeyException("uniq_user_date");
                return true;
            }
        };
        assertTrue(service.doCheckin(7L));
        assertFalse(service.doCheckin(7L));
    }

    @Test void downloadsCsvAsAttachmentAndPreservesQuotedMultilineCells() {
        var log = new PermissionOperationLog(); log.setId(8L); log.setOperationResult(1);
        log.setTargetName("甲,\"乙\"\n丙"); log.setOperatorName("=1+2");
        var mapper = mock(PermissionOperationLogMapper.class);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(log));
        var logs = new PermissionLogServiceImpl();
        ReflectionTestUtils.setField(logs, "permissionOperationLogMapper", mapper);
        var controller = new PermissionManagementController();
        ReflectionTestUtils.setField(controller, "permissionLogService", logs);
        var query = new PermissionOperationLogQueryRequest();
        var response = controller.exportOperationLogs(query, "csv");
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("attachment"));
        String csv = new String(response.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.contains("\"甲,\"\"乙\"\"\n丙\""));
        assertTrue(csv.contains("\"'=1+2\""));
        assertEquals(400, controller.exportOperationLogs(query, "excel").getStatusCode().value());
    }

    @Test void uploadUrlUsesSameKeyAndBucketAsStorage() {
        OssConfig config = new OssConfig(); config.setBucketName("custom-bucket"); config.setEndpoint("oss-cn-beijing-internal.aliyuncs.com");
        OSS oss = mock(OSS.class);
        var service = new FileServiceImpl();
        ReflectionTestUtils.setField(service, "ossConfig", config);
        ReflectionTestUtils.setField(service, "ossClient", oss);
        var url = service.fileUpload(new MockMultipartFile("file", "pic.png", "image/png", new byte[]{1}));
        var key = ArgumentCaptor.forClass(String.class);
        verify(oss).putObject(eq("custom-bucket"), key.capture(), any(InputStream.class));
        assertEquals("https://custom-bucket.oss-cn-beijing.aliyuncs.com/" + key.getValue(), url);
        config.setPublicBaseUrl("https://cdn.example.org/assets/");
        assertEquals("https://cdn.example.org/assets/" + key.getValue(), config.objectUrl(key.getValue()));
    }
}
