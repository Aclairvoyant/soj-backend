package com.sjdddd.sojbackend.model.event;

import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 比赛积分变化事件
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ContestRatingChangedEvent extends MessageEvent {
    
    public ContestRatingChangedEvent(Long recipientId, Long contestId, String contestTitle, 
                                   Integer oldRating, Integer newRating, Integer rank) {
        super(MessageType.RATING_CHANGE, null, recipientId);
        setSourceType("CONTEST");
        setSourceId(contestId);
        addData("contestId", contestId);
        addData("contestTitle", contestTitle);
        addData("oldRating", oldRating);
        addData("newRating", newRating);
        addData("ratingChange", newRating - oldRating);
        addData("rank", rank);
    }
    
    @Override
    public String generateAggregateKey() {
        // 积分变化消息不聚合，每个比赛单独通知
        return String.format("%s_%d_%d", getMessageType().getCode(), getRecipientId(), getSourceId());
    }
    
    @Override
    public String generateUrl() {
        return "/contest/" + getSourceId() + "/ranking";
    }
    
    public Long getContestId() {
        return getLongData("contestId");
    }
    
    public String getContestTitle() {
        return getStringData("contestTitle");
    }
    
    public Integer getOldRating() {
        return getIntegerData("oldRating");
    }
    
    public Integer getNewRating() {
        return getIntegerData("newRating");
    }
    
    public Integer getRatingChange() {
        return getIntegerData("ratingChange");
    }
    
    public Integer getRank() {
        return getIntegerData("rank");
    }
}
