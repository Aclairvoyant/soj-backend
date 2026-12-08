package com.sjdddd.sojbackend.model.vo;

import com.sjdddd.sojbackend.model.entity.Post;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.Serializable;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * 帖子视图
 */
@Data
public class PostVO implements Serializable {

    private static final JsonMapper JSON_MAPPER = JsonMapper.shared();

    private Long id;

    private String title;

    private String content;

    private Integer thumbNum;

    private Integer favourNum;

    private Long userId;

    private Date createTime;

    private Date updateTime;

    private List<String> tagList;

    private UserVO user;

    private Boolean hasThumb;

    private Boolean hasFavour;

    /**
     * 包装类转对象
     */
    public static Post voToObj(PostVO postVO) {
        if (postVO == null) {
            return null;
        }
        Post post = new Post();
        BeanUtils.copyProperties(postVO, post);
        List<String> tagList = postVO.getTagList();
        if (tagList != null) {
            post.setTags(JSON_MAPPER.writeValueAsString(tagList));
        }
        return post;
    }

    /**
     * 对象转包装类
     */
    public static PostVO objToVo(Post post) {
        if (post == null) {
            return null;
        }
        PostVO postVO = new PostVO();
        BeanUtils.copyProperties(post, postVO);
        if (StringUtils.isNotBlank(post.getTags())) {
            postVO.setTagList(JSON_MAPPER.readValue(post.getTags(), new TypeReference<List<String>>() {}));
        } else {
            postVO.setTagList(Collections.emptyList());
        }
        return postVO;
    }
}
