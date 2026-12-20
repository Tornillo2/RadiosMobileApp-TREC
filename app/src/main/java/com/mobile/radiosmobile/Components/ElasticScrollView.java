package com.mobile.radiosmobile.Components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;
import android.widget.Scroller;

public class ElasticScrollView extends ScrollView {

    private static final float ELASTIC_FACTOR = 0.5f;
    private static final int INVALID_POINTER = -1;

    private float mLastMotionY;
    private int mActivePointerId = INVALID_POINTER;
    private View mContentView;
    private Scroller mScroller;

    public ElasticScrollView(Context context) {
        super(context);
        init(context);
    }

    public ElasticScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ElasticScrollView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context);
    }

    private void init(Context context) {
        mScroller = new Scroller(context);
        setOverScrollMode(OVER_SCROLL_ALWAYS);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        if (getChildCount() > 0) {
            mContentView = getChildAt(0);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                mLastMotionY = ev.getY();
                mActivePointerId = ev.getPointerId(0);
                break;
            case MotionEvent.ACTION_MOVE:
                final int pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex == -1) {
                    break;
                }

                final float y = ev.getY(pointerIndex);
                final float yDiff = Math.abs(y - mLastMotionY);

                if (yDiff > 0) {
                    return true;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                mActivePointerId = INVALID_POINTER;
                break;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (mContentView == null) {
            return super.onTouchEvent(ev);
        }

        switch (ev.getAction()) {
            case MotionEvent.ACTION_MOVE:
                final int pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex == -1) {
                    break;
                }

                final float y = ev.getY(pointerIndex);
                final float deltaY = mLastMotionY - y;
                mLastMotionY = y;

                if (isAtTop() && deltaY < 0) {
                    float scale = 1 + Math.abs(deltaY) * ELASTIC_FACTOR / mContentView.getHeight();
                    mContentView.setPivotY(0);
                    mContentView.setScaleY(scale);
                } else if (isAtBottom() && deltaY > 0) {
                    float scale = 1 + Math.abs(deltaY) * ELASTIC_FACTOR / mContentView.getHeight();
                    mContentView.setPivotY(mContentView.getHeight());
                    mContentView.setScaleY(scale);
                } else {
                    resetScale();
                }

                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                resetScale();
                break;
        }

        return super.onTouchEvent(ev);
    }

    private boolean isAtTop() {
        return !canScrollVertically(-1);
    }

    private boolean isAtBottom() {
        return !canScrollVertically(1);
    }

    private void resetScale() {
        if (mContentView != null) {
            mContentView.animate().scaleY(1).setDuration(200).start();
        }
    }
}
