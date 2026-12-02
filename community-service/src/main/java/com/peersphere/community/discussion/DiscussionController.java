package com.peersphere.community.discussion;

import com.peersphere.community.common.CurrentUser;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.discussion.DiscussionDtos.CommentResponse;
import com.peersphere.community.discussion.DiscussionDtos.CreateCommentRequest;
import com.peersphere.community.discussion.DiscussionDtos.CreatePostRequest;
import com.peersphere.community.discussion.DiscussionDtos.PostDetail;
import com.peersphere.community.discussion.DiscussionDtos.PostSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class DiscussionController {

    private final DiscussionService service;

    public DiscussionController(DiscussionService service) {
        this.service = service;
    }

    @PostMapping("/communities/{id}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetail createPost(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                 @Valid @RequestBody CreatePostRequest request) {
        return service.createPost(CurrentUser.from(jwt).id(), id, request);
    }

    @GetMapping("/communities/{id}/posts")
    public PageResponse<PostSummary> listPosts(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                               @RequestParam(name = "type", required = false) PostType type,
                                               @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.listPosts(CurrentUser.from(jwt).id(), id, type, Math.max(page, 0));
    }

    @GetMapping("/posts/{id}")
    public PostDetail getPost(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.getPost(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.deletePost(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse comment(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                   @Valid @RequestBody CreateCommentRequest request) {
        return service.comment(CurrentUser.from(jwt).id(), id, request);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.deleteComment(CurrentUser.from(jwt).id(), id);
    }
}
