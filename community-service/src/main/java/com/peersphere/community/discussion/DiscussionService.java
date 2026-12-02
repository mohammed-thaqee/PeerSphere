package com.peersphere.community.discussion;

import com.peersphere.community.common.ApiException;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.community.CommunityRepository;
import com.peersphere.community.community.Membership;
import com.peersphere.community.community.MembershipGuard;
import com.peersphere.community.discussion.DiscussionDtos.CommentResponse;
import com.peersphere.community.discussion.DiscussionDtos.CreateCommentRequest;
import com.peersphere.community.discussion.DiscussionDtos.CreatePostRequest;
import com.peersphere.community.discussion.DiscussionDtos.PostDetail;
import com.peersphere.community.discussion.DiscussionDtos.PostSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Posts and comments are visible only to members of the community. */
@Service
@Transactional
public class DiscussionService {

    private final PostRepository posts;
    private final CommentRepository comments;
    private final CommunityRepository communities;
    private final MembershipGuard guard;
    private final Clock clock;

    public DiscussionService(PostRepository posts, CommentRepository comments, CommunityRepository communities,
                             MembershipGuard guard, Clock clock) {
        this.posts = posts;
        this.comments = comments;
        this.communities = communities;
        this.guard = guard;
        this.clock = clock;
    }

    public PostDetail createPost(UUID userId, UUID communityId, CreatePostRequest request) {
        if (!communities.existsById(communityId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Community not found");
        }
        PostType type = request.type() == null ? PostType.DISCUSSION : request.type();
        if (type == PostType.ANNOUNCEMENT) {
            guard.requireStaff(communityId, userId);
        } else {
            guard.requireMember(communityId, userId);
        }
        Post saved = posts.save(new Post(communityId, userId, type, request.title().strip(), request.body(),
                clock.instant()));
        return new PostDetail(PostSummary.from(saved), saved.getBody(), List.of());
    }

    @Transactional(readOnly = true)
    public PageResponse<PostSummary> listPosts(UUID userId, UUID communityId, PostType type, int page) {
        guard.requireMember(communityId, userId);
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("lastActivityAt")));
        Page<Post> result = type == null
                ? posts.findByCommunityId(communityId, request)
                : posts.findByCommunityIdAndType(communityId, type, request);
        return PageResponse.of(result, PostSummary::from);
    }

    @Transactional(readOnly = true)
    public PostDetail getPost(UUID userId, UUID postId) {
        Post post = posts.findById(postId).orElseThrow(DiscussionService::postNotFound);
        guard.requireMember(post.getCommunityId(), userId);
        List<CommentResponse> list = comments.findByPostIdOrderByCreatedAtAsc(postId).stream()
                .map(CommentResponse::from).toList();
        return new PostDetail(PostSummary.from(post), post.getBody(), list);
    }

    public CommentResponse comment(UUID userId, UUID postId, CreateCommentRequest request) {
        Post post = posts.findByIdForUpdate(postId).orElseThrow(DiscussionService::postNotFound);
        guard.requireMember(post.getCommunityId(), userId);
        Comment saved = comments.save(new Comment(postId, userId, request.body(), clock.instant()));
        post.commentAdded(clock.instant());
        return CommentResponse.from(saved);
    }

    /** The author, the owner or a moderator can delete a post. Its comments go with it. */
    public void deletePost(UUID userId, UUID postId) {
        Post post = posts.findById(postId).orElseThrow(DiscussionService::postNotFound);
        Membership membership = guard.requireMember(post.getCommunityId(), userId);
        if (!post.getAuthorId().equals(userId) && !membership.isStaff()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot delete this post");
        }
        posts.delete(post);
    }

    public void deleteComment(UUID userId, UUID commentId) {
        Comment comment = comments.findById(commentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Comment not found"));
        Post post = posts.findByIdForUpdate(comment.getPostId()).orElseThrow(DiscussionService::postNotFound);
        Membership membership = guard.requireMember(post.getCommunityId(), userId);
        if (!comment.getAuthorId().equals(userId) && !membership.isStaff()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot delete this comment");
        }
        comments.delete(comment);
        post.commentRemoved();
    }

    private static ApiException postNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Post not found");
    }
}
