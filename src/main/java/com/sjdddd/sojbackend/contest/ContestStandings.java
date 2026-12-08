package com.sjdddd.sojbackend.contest;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.contest.*;
import com.sjdddd.sojbackend.model.dto.question.JudgeConfig;
import com.sjdddd.sojbackend.model.dto.question.SubtaskConfig;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.*;
import java.util.stream.Collectors;

/** Pure standings calculation. Every public representation uses these same eligible submissions. */
public final class ContestStandings {
    private ContestStandings() {}
    @Data @EqualsAndHashCode(callSuper = true)
    public static class Problem extends ContestProblemResult {
        private String title;
        private int fullScore;
        private double scoreRate;
        private int wrongSubmitCount;
        private Date bestSubmitTime;
        private Boolean isFirstFullScore = false;
        private Map<String, IOIProblemResult.SubtaskResult> subtaskResults = new LinkedHashMap<>();
        private int completedSubtaskCount;
        private int totalSubtaskCount;
        private List<ContestSubmission> submissions = new ArrayList<>();
    }
    @Data
    public static class Row {
        private ContestRankingVO ranking;
        private List<Problem> problems;
        private Long virtualParticipationId;
    }
    public static int minutes(Date start, Date end) {
        return start == null || end == null ? 0 : (int)Math.max(0, (end.getTime() - start.getTime()) / 60000);
    }
    public static Date freezeTime(Contest contest) {
        long duration = contest.getEndTime().getTime() - contest.getStartTime().getTime();
        // Preserve the final-hour rule; short contests freeze only for their final fifth.
        return new Date(contest.getEndTime().getTime() - (duration > 3600000L ? 3600000L : duration / 5));
    }
    public static List<Row> calculate(Contest contest, List<ContestQuestion> questions,
            Map<Long, Question> questionDetails, Collection<Long> officialUsers,
            List<ContestVirtualParticipation> virtuals, List<ContestSubmission> all,
            boolean frozen, Set<Long> revealed, Integer category) {
        List<Row> rows = new ArrayList<>();
        if (category == null || category == 0) for (Long user : new LinkedHashSet<>(officialUsers))
            rows.add(row(contest, questions, questionDetails, user, null, all, frozen && !revealed.contains(user)));
        if (category == null || category == 1) for (var virtual : virtuals)
            rows.add(row(contest, questions, questionDetails, virtual.getUserId(), virtual, all, false));
        Comparator<Row> merit = Comparator.<Row>comparingInt(r -> r.getRanking().getTotalScore()).reversed()
            .thenComparingInt(r -> r.getRanking().getTotalTime());
        rows.sort(merit.thenComparing(r -> r.getRanking().getUserId())
            .thenComparingInt(r -> r.getRanking().getParticipationType()));
        int position = 0, rank = 0;
        Row previous = null;
        for (Row row : rows) {
            position++;
            if (previous == null || merit.compare(previous, row) != 0) rank = position;
            row.getRanking().setRank(rank);
            previous = row;
        }
        // First solve is category-specific, and only includes visible submissions.
        for (ContestQuestion q : questions) {
            Date first = rows.stream().flatMap(r -> r.getProblems().stream())
                .filter(p -> q.getQuestionId().equals(p.getQuestionId())).map(Problem::getFirstAcceptTime)
                .filter(Objects::nonNull).min(Date::compareTo).orElse(null);
            for (Row row : rows) for (Problem p : row.getProblems()) if (q.getQuestionId().equals(p.getQuestionId())) {
                p.setIsFirstAccept(first != null && first.equals(p.getFirstAcceptTime()));
                p.setIsFirstFullScore(p.getIsFirstAccept());
            }
        }
        return rows;
    }
    private static Row row(Contest contest, List<ContestQuestion> questions, Map<Long, Question> details,
            Long userId, ContestVirtualParticipation virtual, List<ContestSubmission> all, boolean frozen) {
        Date start = virtual == null ? contest.getStartTime() : virtual.getStartTime();
        Date end = virtual == null ? contest.getEndTime() : virtual.getEndTime();
        if (end == null && virtual != null && virtual.getDuration() != null)
            end = new Date(start.getTime() + virtual.getDuration() * 60000L);
        final Date deadline = end;
        Date cutoff = frozen ? freezeTime(contest) : end;
        final Date visibleCutoff = cutoff;
        List<ContestSubmission> submissions = all.stream().filter(s -> userId.equals(s.getUserId()))
            .filter(s -> Integer.valueOf(virtual == null ? 0 : 1).equals(s.getIsVirtual() == null ? 0 : s.getIsVirtual()))
            .filter(s -> virtual == null || Objects.equals(virtual.getId(), s.getVirtualParticipationId()))
            .filter(s -> s.getSubmitTime() != null && !s.getSubmitTime().before(start))
            .filter(s -> deadline != null && s.getSubmitTime().before(deadline))
            .filter(s -> visibleCutoff == null || s.getSubmitTime().before(visibleCutoff))
            .sorted(Comparator.comparing(ContestSubmission::getSubmitTime).thenComparing(ContestSubmission::getId,
                    Comparator.nullsLast(Comparator.naturalOrder()))).toList();
        ContestRankingVO vo = new ContestRankingVO();
        vo.setUserId(userId); vo.setParticipationType(virtual == null ? 0 : 1);
        vo.setParticipationTypeName(virtual == null ? "正式参赛" : "虚拟参赛");
        vo.setIsVirtualRank(virtual != null); vo.setVirtualStartTime(virtual == null ? null : start); vo.setIsFrozen(frozen);
        List<Problem> problems = new ArrayList<>();
        int totalScore = 0, totalTime = 0, solved = 0, submits = 0;
        Date last = null;
        for (ContestQuestion question : questions) {
            Problem p = problem(contest, question, details.get(question.getQuestionId()), submissions, start);
            problems.add(p); totalScore += p.getScore(); totalTime += p.getTotalTime(); submits += p.getSubmitCount();
            if (p.getStatus() == 2) solved++;
            if (p.getLastSubmitTime() != null && (last == null || last.before(p.getLastSubmitTime()))) last = p.getLastSubmitTime();
        }
        vo.setTotalScore(totalScore); vo.setTotalTime(totalTime); vo.setAcceptCount(solved);
        vo.setSubmitCount(submits); vo.setLastSubmitTime(last);
        vo.setProblemResults(new ArrayList<>(problems));
        Row row = new Row(); row.setRanking(vo); row.setProblems(problems);
        row.setVirtualParticipationId(virtual == null ? null : virtual.getId());
        return row;
    }
    private static Problem problem(Contest contest, ContestQuestion question, Question detail,
            List<ContestSubmission> submissions, Date start) {
        boolean acm = Integer.valueOf(1).equals(contest.getType());
        int full = question.getScore() == null ? 100 : question.getScore();
        Problem p = new Problem();
        p.setQuestionId(question.getQuestionId()); p.setTitle(detail == null ? "" : detail.getTitle());
        int order = question.getSortOrder() == null ? 1 : question.getSortOrder();
        p.setTitleAlias(String.valueOf((char)('A' + order - 1)));
        p.setFullScore(full); p.setScore(0); p.setAcceptCount(0); p.setPenaltyTime(0); p.setTotalTime(0);
        p.setSubmissions(submissions.stream().filter(s -> question.getQuestionId().equals(s.getQuestionId())).toList());
        p.setSubmitCount(p.getSubmissions().size());
        configureSubtasks(p, detail);
        int wrong = 0, best = 0;
        for (var s : p.getSubmissions()) {
            p.setLastSubmitTime(s.getSubmitTime());
            if (s.getStatus() == null || s.getStatus() < 2) continue;
            int score = Math.max(0, Math.min(full, s.getScore() == null ? 0 : s.getScore()));
            boolean accepted = Integer.valueOf(2).equals(s.getStatus());
            if (!acm && accepted) score = full;
            if (accepted) {
                p.setAcceptCount(p.getAcceptCount() + 1);
                if (p.getFirstAcceptTime() == null) p.setFirstAcceptTime(s.getSubmitTime());
            }
            if (acm) {
                if (p.getFirstAcceptTime() == null && !systemError(s)) wrong++;
            } else if (score > best) {
                best = score; p.setBestSubmitTime(s.getSubmitTime());
            }
            // Subtask data is taken from the best whole submission, consistent with total score.
            if (!acm && score == best && Objects.equals(p.getBestSubmitTime(), s.getSubmitTime())) readSubtasks(p, s);
        }
        int penalty = contest.getPenaltyTime() == null ? 20 : contest.getPenaltyTime();
        p.setWrongSubmitCount(wrong);
        if (acm && p.getFirstAcceptTime() != null) {
            p.setScore(100); p.setPenaltyTime(wrong * penalty);
            p.setTotalTime(minutes(start, p.getFirstAcceptTime()) + p.getPenaltyTime());
        } else if (!acm) {
            p.setScore(best); p.setTotalTime(minutes(start, p.getBestSubmitTime()));
        }
        p.setScoreRate(p.getScore() / (double)(acm ? 100 : full));
        p.setStatus(p.getScore() >= (acm ? 100 : full) ? 2 : p.getSubmitCount() > 0 ? 1 : 0);
        p.setStatusName(p.getStatus() == 2 ? "已通过" : p.getStatus() == 1 ? "已提交" : "未提交");
        return p;
    }
    private static boolean systemError(ContestSubmission s) {
        return s.getJudgeInfo() != null && s.getJudgeInfo().contains("System Error");
    }
    private static void configureSubtasks(Problem p, Question q) {
        if (q == null || q.getJudgeConfig() == null) return;
        JudgeConfig config = JSONUtil.toBean(q.getJudgeConfig(), JudgeConfig.class);
        if (!Boolean.TRUE.equals(config.getEnableSubtasks()) || config.getSubtasks() == null) return;
        int configuredFull = config.getTotalScore() == null ? config.getSubtasks().stream().mapToInt(s -> s.getScore() == null ? 0 : s.getScore()).sum() : config.getTotalScore();
        for (SubtaskConfig task : config.getSubtasks()) {
            IOIProblemResult.SubtaskResult result = new IOIProblemResult.SubtaskResult();
            String id = String.valueOf(task.getSubtaskNumber());
            result.setSubtaskId(id); result.setSubtaskName(task.getSubtaskName());
            result.setFullScore(configuredFull > 0 ? (int)Math.round(task.getScore() * (double)p.getFullScore() / configuredFull) : 0);
            result.setScore(0); result.setScoreRate(0.0); result.setIsCompleted(false); result.setStatus("未完成");
            p.getSubtaskResults().put(id, result);
        }
        p.setTotalSubtaskCount(p.getSubtaskResults().size());
    }
    private static void readSubtasks(Problem p, ContestSubmission s) {
        if (s.getJudgeInfo() == null || p.getSubtaskResults().isEmpty()) return;
        var json = JSONUtil.parseObj(s.getJudgeInfo());
        String scores = json.getStr("subtaskScores");
        if (scores == null || !JSONUtil.isTypeJSONArray(scores)) return;
        for (var raw : JSONUtil.parseArray(scores)) {
            var data = JSONUtil.parseObj(raw);
            var target = p.getSubtaskResults().get(data.getStr("subtaskNumber"));
            if (target == null) continue;
            int full = data.getInt("maxScore", data.getInt("fullScore", 0));
            int score = data.getInt("score", 0);
            int scaled = full > 0 ? (int)Math.round(score * (double)target.getFullScore() / full) : 0;
            target.setScore(scaled); target.setScoreRate(full > 0 ? score / (double)full : 0.0);
            target.setIsCompleted(full > 0 && score >= full); target.setStatus(Boolean.TRUE.equals(target.getIsCompleted()) ? "已完成" : "未完成");
        }
        p.setCompletedSubtaskCount((int)p.getSubtaskResults().values().stream().filter(t -> Boolean.TRUE.equals(t.getIsCompleted())).count());
    }
}
