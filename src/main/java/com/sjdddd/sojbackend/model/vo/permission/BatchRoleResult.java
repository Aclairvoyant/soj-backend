package com.sjdddd.sojbackend.model.vo.permission;

import java.util.List;

public record BatchRoleResult(List<String> succeeded, List<Failure> failed) {
    public record Failure(String userId, String reason) {}
}
