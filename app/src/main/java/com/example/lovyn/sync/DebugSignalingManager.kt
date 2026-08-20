package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.model.CallAnswer
import com.example.lovyn.data.model.CallHangup
import com.example.lovyn.data.model.CallOffer
import com.example.lovyn.data.model.IceCandidateMessage
import com.example.lovyn.network.CallSignalingManager

class DebugSignalingManager(context: Context) : CallSignalingManager(context) {
    override suspend fun sendOffer(offer: CallOffer): Boolean = true
    override suspend fun sendAnswer(answer: CallAnswer): Boolean = true
    override suspend fun sendIceCandidate(candidate: IceCandidateMessage): Boolean = true
    override suspend fun sendHangup(hangup: CallHangup): Boolean = true
}
